from __future__ import annotations

from fastapi import APIRouter, Depends, Header, Query, Request, Response

from app.core.config import settings
from app.core.errors import forbidden
from app.core.security import AuthenticatedUser, get_current_user
from app.integrations.telegram_bot import TelegramService
from app.integrations.whatsapp_cloud import WhatsAppService
from app.schemas.phase6 import (
    DispatchNotificationRequest,
    NotificationPreferencesUpdate,
    WhatsAppLinkRequest,
)
from app.services.finance_service import FinanceService
from app.services.household_service import HouseholdService
from app.services.notification_service import NotificationService

notifications_router = APIRouter(prefix="/api/v1")


def get_notification_service() -> NotificationService:
    raise RuntimeError("NotificationService dependency not wired.")


def get_whatsapp_service() -> WhatsAppService:
    raise RuntimeError("WhatsAppService dependency not wired.")


def get_telegram_service() -> TelegramService:
    raise RuntimeError("TelegramService dependency not wired.")


def get_house_svc_for_notif() -> HouseholdService:
    raise RuntimeError("HouseholdService dependency not wired.")


def get_finance_svc_for_notif() -> FinanceService:
    raise RuntimeError("FinanceService dependency not wired.")


@notifications_router.get("/settings/notifications")
def get_notification_prefs(
    user: AuthenticatedUser = Depends(get_current_user),
    svc: NotificationService = Depends(get_notification_service),
):
    return {"success": True, "data": svc.get_preferences(user.uid)}


@notifications_router.put("/settings/notifications")
def update_notification_prefs(
    body: NotificationPreferencesUpdate,
    user: AuthenticatedUser = Depends(get_current_user),
    svc: NotificationService = Depends(get_notification_service),
):
    return {"success": True, "data": svc.update_preferences(user.uid, body)}


@notifications_router.post("/settings/integrations/whatsapp/link")
def link_whatsapp(
    body: WhatsAppLinkRequest,
    user: AuthenticatedUser = Depends(get_current_user),
    wa: WhatsAppService = Depends(get_whatsapp_service),
):
    return {"success": True, "data": wa.link_account(user.uid, body.phone_e164, body.consent_given)}


@notifications_router.post("/settings/integrations/telegram/link-code")
def create_telegram_link_code(
    user: AuthenticatedUser = Depends(get_current_user),
    tg: TelegramService = Depends(get_telegram_service),
):
    return {"success": True, "data": tg.create_link_code(user.uid)}


@notifications_router.post("/notifications/dispatch")
def dispatch_notification(
    body: DispatchNotificationRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    house: HouseholdService = Depends(get_house_svc_for_notif),
    svc: NotificationService = Depends(get_notification_service),
):
    house.require_active_member(x_household_id, user.uid)
    return {"success": True, "data": svc.dispatch(x_household_id, body)}


@notifications_router.get("/webhooks/whatsapp")
def verify_whatsapp_webhook(
    hub_mode: str = Query(alias="hub.mode", default=""),
    hub_verify_token: str = Query(alias="hub.verify_token", default=""),
    hub_challenge: str = Query(alias="hub.challenge", default=""),
):
    if hub_mode == "subscribe" and settings.whatsapp_verify_token and hub_verify_token == settings.whatsapp_verify_token:
        return Response(content=hub_challenge, media_type="text/plain")
    raise forbidden("WEBHOOK_VERIFICATION_FAILED", "Invalid WhatsApp verify token.")


@notifications_router.post("/webhooks/whatsapp")
async def whatsapp_webhook(
    request: Request,
    x_hub_signature_256: str | None = Header(default=None),
    wa: WhatsAppService = Depends(get_whatsapp_service),
):
    raw_body = await request.body()
    if not wa.verify_webhook_signature(raw_body, x_hub_signature_256, settings.whatsapp_app_secret):
        raise forbidden("INVALID_WEBHOOK_SIGNATURE", "Invalid X-Hub-Signature-256.")

    payload = await request.json()
    for entry in payload.get("entry", []):
        for change in entry.get("changes", []):
            for msg in change.get("value", {}).get("messages", []):
                text = (msg.get("text", {}).get("body") or "").strip().upper()
                sender_phone = "+" + msg.get("from", "").lstrip("+")
                if text in ("STOP", "UNSUBSCRIBE"):
                    wa.opt_out_by_phone(sender_phone)
    return {"success": True}


@notifications_router.post("/webhooks/telegram")
async def telegram_webhook(
    request: Request,
    x_telegram_bot_api_secret_token: str | None = Header(default=None),
    tg: TelegramService = Depends(get_telegram_service),
    house: HouseholdService = Depends(get_house_svc_for_notif),
    fin: FinanceService = Depends(get_finance_svc_for_notif),
):
    if not settings.telegram_webhook_secret or x_telegram_bot_api_secret_token != settings.telegram_webhook_secret:
        raise forbidden("INVALID_TELEGRAM_SECRET", "Invalid Telegram webhook secret token.")

    payload = await request.json()
    message = payload.get("message", {})
    chat_id = str(message.get("chat", {}).get("id", ""))
    text = (message.get("text") or "").strip()

    if text.startswith("/start "):
        code = text.split(" ", 1)[1]
        link = tg.complete_link_from_bot(code, chat_id)
        tg.send_to_user(link["uid"], "Namba Veedu linked! Commands: /balance")
        return {"success": True, "linked_uid": link["uid"]}

    uid = tg.get_linked_uid_by_chat(chat_id)
    if not uid:
        raise forbidden("TELEGRAM_UNLINKED", "Link your Telegram account in the Namba Veedu app first.")

    if text == "/balance":
        profile = house.get_user_profile(uid)
        hid = profile.get("active_household_id")
        if not hid:
            tg.send_to_user(uid, "No active household selected.")
            return {"success": True}
        bal = fin.compute_member_balances(hid, uid)["balances_paise"].get(uid, 0)
        tg.send_to_user(uid, f"Your net balance: Rs. {bal / 100:.2f}")
    return {"success": True}
