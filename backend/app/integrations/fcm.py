from __future__ import annotations

import hashlib
from typing import Any, Protocol

from app.core.firebase import DocumentStore, utc_now


class FcmTransport(Protocol):
    def send_multicast(
        self,
        tokens: list[str],
        title: str,
        body: str,
        data: dict[str, str] | None = None,
    ) -> dict[str, Any]:
        ...


class FirebaseAdminFcmTransport:
    """Live FCM sender using firebase_admin.messaging."""

    def send_multicast(
        self,
        tokens: list[str],
        title: str,
        body: str,
        data: dict[str, str] | None = None,
    ) -> dict[str, Any]:
        if not tokens:
            return {"success_count": 0, "failure_count": 0}
        from firebase_admin import messaging

        msg = messaging.MulticastMessage(
            notification=messaging.Notification(title=title, body=body),
            data=data or {},
            tokens=tokens,
        )
        resp = messaging.send_each_for_multicast(msg)
        return {"success_count": resp.success_count, "failure_count": resp.failure_count}


class FcmService:
    def __init__(self, store: DocumentStore, transport: FcmTransport | None = None) -> None:
        self._store = store
        self._transport = transport or FirebaseAdminFcmTransport()

    def register_device_token(self, uid: str, fcm_token: str, platform: str = "ANDROID") -> dict[str, Any]:
        token_id = hashlib.sha256(fcm_token.encode("utf-8")).hexdigest()[:24]
        doc = {
            "id": token_id,
            "uid": uid,
            "fcm_token": fcm_token,
            "platform": platform,
            "is_active": True,
            "updated_at": utc_now().isoformat(),
        }
        self._store.set_doc(f"device_tokens/{token_id}", doc)
        return doc

    def send_to_users(
        self,
        target_uids: list[str],
        title: str,
        body: str,
        data: dict[str, str] | None = None,
    ) -> dict[str, Any]:
        tokens: list[str] = []
        for uid in set(target_uids):
            docs = self._store.query_collection(
                "device_tokens",
                filters=[("uid", "==", uid), ("is_active", "==", True)],
                limit=10,
            )
            tokens.extend(d["fcm_token"] for d in docs if d.get("fcm_token"))
        if not tokens:
            return {"success_count": 0, "failure_count": 0}
        return self._transport.send_multicast(tokens, title, body, data)
