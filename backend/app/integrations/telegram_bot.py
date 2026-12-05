from __future__ import annotations

import secrets
from typing import Any, Protocol

from app.core.config import settings
from app.core.errors import bad_request, forbidden
from app.core.firebase import DocumentStore, utc_now


class TelegramTransport(Protocol):
    def send_message(self, chat_id: str, text: str) -> dict[str, Any]:
        ...


class LiveTelegramTransport:
    """Official Telegram Bot API transport."""

    def send_message(self, chat_id: str, text: str) -> dict[str, Any]:
        import httpx

        if not settings.telegram_bot_token:
            raise bad_request("TELEGRAM_NOT_CONFIGURED", "TELEGRAM_BOT_TOKEN is not configured.")
        url = f"https://api.telegram.org/bot{settings.telegram_bot_token}/sendMessage"
        resp = httpx.post(url, json={"chat_id": chat_id, "text": text}, timeout=15.0)
        if resp.status_code >= 400:
            raise bad_request("TELEGRAM_SEND_FAILED", f"Telegram API error {resp.status_code}: {resp.text}")
        return resp.json()


class TelegramService:
    def __init__(self, store: DocumentStore, transport: TelegramTransport | None = None) -> None:
        self._store = store
        self._transport = transport or LiveTelegramTransport()

    def create_link_code(self, uid: str) -> dict[str, Any]:
        code = secrets.token_hex(3).upper()
        doc = {
            "code": code,
            "uid": uid,
            "used": False,
            "created_at": utc_now().isoformat(),
        }
        self._store.set_doc(f"telegram_link_codes/{code}", doc)
        return doc

    def complete_link_from_bot(self, code: str, chat_id: str) -> dict[str, Any]:
        norm = code.strip().upper()
        code_doc = self._store.get_doc(f"telegram_link_codes/{norm}")
        if not code_doc or code_doc.get("used"):
            raise bad_request("INVALID_LINK_CODE", "Telegram verification code is invalid or already used.")
        uid = code_doc["uid"]
        now = utc_now().isoformat()
        link = {
            "uid": uid,
            "platform": "TELEGRAM",
            "external_id": str(chat_id),
            "consent_given": True,
            "opted_out_at": None,
            "verified_at": now,
            "updated_at": now,
        }
        self._store.set_doc(f"messaging_account_links/tg_{uid}", link)
        self._store.set_doc(f"telegram_link_codes/{norm}", {"used": True}, merge=True)
        return link

    def get_linked_uid_by_chat(self, chat_id: str) -> str | None:
        links = self._store.query_collection(
            "messaging_account_links",
            filters=[("platform", "==", "TELEGRAM"), ("external_id", "==", str(chat_id))],
            limit=1,
        )
        if not links:
            return None
        return links[0]["uid"]

    def send_to_user(self, uid: str, text: str) -> dict[str, Any]:
        link = self._store.get_doc(f"messaging_account_links/tg_{uid}")
        if not link or not link.get("consent_given") or link.get("opted_out_at"):
            raise forbidden("TELEGRAM_NOT_LINKED", "User has not linked Telegram.")
        return self._transport.send_message(link["external_id"], text)
