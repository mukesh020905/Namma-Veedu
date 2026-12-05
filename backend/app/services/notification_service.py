from __future__ import annotations

import uuid
from datetime import datetime
from typing import Any
from zoneinfo import ZoneInfo

from app.core.firebase import DocumentStore, utc_now
from app.integrations.fcm import FcmService
from app.integrations.telegram_bot import TelegramService
from app.integrations.whatsapp_cloud import WhatsAppService
from app.schemas.phase6 import DispatchNotificationRequest, NotificationPreferencesUpdate
from app.services.household_service import HouseholdService

DEFAULT_CHANNELS = {
    "IN_APP": True,
    "FCM": True,
    "WHATSAPP": False,
    "TELEGRAM": False,
    "EMAIL": False,
}


class NotificationService:
    def __init__(
        self,
        store: DocumentStore,
        house_svc: HouseholdService,
        fcm_svc: FcmService,
        wa_svc: WhatsAppService,
        tg_svc: TelegramService,
    ) -> None:
        self._store = store
        self._house = house_svc
        self._fcm = fcm_svc
        self._wa = wa_svc
        self._tg = tg_svc

    def get_preferences(self, uid: str) -> dict[str, Any]:
        pref = self._store.get_doc(f"notification_preferences/{uid}")
        if pref:
            return pref
        return {
            "uid": uid,
            "channels_config": dict(DEFAULT_CHANNELS),
            "quiet_hours_start": "22:30",
            "quiet_hours_end": "07:00",
            "timezone": "Asia/Kolkata",
            "custom_reminder_times": {"RENT_DUE": "09:00", "FOOD_ATTENDANCE_REMINDER": "18:00"},
        }

    def update_preferences(self, uid: str, body: NotificationPreferencesUpdate) -> dict[str, Any]:
        current = self.get_preferences(uid)
        updated = dict(current)
        if body.channels_config is not None:
            merged = dict(current.get("channels_config", DEFAULT_CHANNELS))
            merged.update(body.channels_config)
            updated["channels_config"] = merged
        if body.quiet_hours_start is not None:
            updated["quiet_hours_start"] = body.quiet_hours_start
        if body.quiet_hours_end is not None:
            updated["quiet_hours_end"] = body.quiet_hours_end
        if body.timezone is not None:
            ZoneInfo(body.timezone)  # Validate IANA timezone
            updated["timezone"] = body.timezone
        if body.custom_reminder_times is not None:
            updated["custom_reminder_times"] = body.custom_reminder_times
        updated["updated_at"] = utc_now().isoformat()
        self._store.set_doc(f"notification_preferences/{uid}", updated)
        return updated

    @staticmethod
    def is_in_quiet_hours(pref: dict[str, Any], now_utc: datetime | None = None) -> bool:
        tz = ZoneInfo(pref.get("timezone", "Asia/Kolkata"))
        local_dt = (now_utc or utc_now()).astimezone(tz)
        hhmm = local_dt.strftime("%H:%M")
        start = pref.get("quiet_hours_start", "22:30")
        end = pref.get("quiet_hours_end", "07:00")
        if start <= end:
            return start <= hhmm < end
        return hhmm >= start or hhmm < end

    def dispatch(
        self,
        household_id: str,
        req: DispatchNotificationRequest,
        now_utc: datetime | None = None,
    ) -> dict[str, Any]:
        idem_key = f"{req.event_type}_{req.entity_id}_{req.target_uid}_{req.bucket}"
        existing = self._store.get_doc(f"idempotency_keys/notif_{idem_key}")
        if existing:
            return {"skipped_duplicate": True, "notification": existing["response_payload"]}

        pref = self.get_preferences(req.target_uid)
        notif_id = str(uuid.uuid4())
        now_iso = (now_utc or utc_now()).isoformat()
        notif_doc = {
            "id": notif_id,
            "household_id": household_id,
            "target_uid": req.target_uid,
            "event_type": req.event_type,
            "title": req.title,
            "body": req.body,
            "is_read": False,
            "idempotency_key": idem_key,
            "created_at": now_iso,
        }
        self._store.set_doc(f"households/{household_id}/notifications/{notif_id}", notif_doc)

        in_quiet = (not req.urgent) and self.is_in_quiet_hours(pref, now_utc=now_utc)
        channels = pref.get("channels_config", DEFAULT_CHANNELS)
        deliveries: list[dict[str, Any]] = []

        for channel, enabled in channels.items():
            if not enabled:
                continue
            status = "DEFERRED_QUIET_HOURS" if (in_quiet and channel != "IN_APP") else "SENT"
            error_msg = None
            if status == "SENT":
                try:
                    if channel == "FCM":
                        self._fcm.send_to_users([req.target_uid], req.title, req.body, {"event_type": req.event_type})
                    elif channel == "WHATSAPP":
                        self._wa.send_individual_reminder(req.target_uid, "namba_veedu_alert", [req.title, req.body])
                    elif channel == "TELEGRAM":
                        self._tg.send_to_user(req.target_uid, f"{req.title}\n{req.body}")
                except Exception as exc:
                    status = "FAILED"
                    error_msg = str(exc)

            del_id = str(uuid.uuid4())
            del_doc = {
                "id": del_id,
                "notification_id": notif_id,
                "channel": channel,
                "status": status,
                "attempt_count": 1,
                "error_message": error_msg,
                "updated_at": now_iso,
            }
            self._store.set_doc(f"notification_deliveries/{del_id}", del_doc)
            deliveries.append(del_doc)

        result = {"skipped_duplicate": False, "notification": notif_doc, "deliveries": deliveries}
        self._store.set_doc(
            f"idempotency_keys/notif_{idem_key}",
            {"key": idem_key, "response_payload": notif_doc, "created_at": now_iso},
        )
        return result

    def run_scheduled_reminders(
        self,
        household_id: str,
        event_type: str,
        bucket: str,
        title: str,
        body: str,
        now_utc: datetime | None = None,
    ) -> dict[str, Any]:
        household = self._store.get_doc(f"households/{household_id}")
        if not household:
            return {"sent": 0, "skipped": 0}
        sent = 0
        skipped = 0
        for uid in household.get("member_uids", []):
            res = self.dispatch(
                household_id,
                DispatchNotificationRequest(
                    target_uid=uid,
                    event_type=event_type,
                    entity_id=household_id,
                    title=title,
                    body=body,
                    bucket=bucket,
                ),
                now_utc=now_utc,
            )
            if res["skipped_duplicate"]:
                skipped += 1
            else:
                sent += 1
        return {"sent": sent, "skipped": skipped}
