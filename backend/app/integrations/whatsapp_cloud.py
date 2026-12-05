from __future__ import annotations

import hashlib
import hmac
from typing import Any, Protocol

from app.core.config import settings
from app.core.errors import bad_request, forbidden
from app.core.firebase import DocumentStore, utc_now


class WhatsAppTransport(Protocol):
    def send_template_message(
        self,
        to_phone_e164: str,
        template_name: str,
        body_params: list[str],
    ) -> dict[str, Any]:
        ...


class MetaWhatsAppCloudTransport:
    """Official Meta WhatsApp Cloud API v21.0 transport."""

    def send_template_message(
        self,
        to_phone_e164: str,
        template_name: str,
        body_params: list[str],
    ) -> dict[str, Any]:
        import httpx

        if not settings.whatsapp_api_token or not settings.whatsapp_phone_number_id:
            raise bad_request("WHATSAPP_NOT_CONFIGURED", "Meta WhatsApp Cloud API credentials are not configured.")
        url = f"https://graph.facebook.com/v21.0/{settings.whatsapp_phone_number_id}/messages"
        payload = {
            "messaging_product": "whatsapp",
            "to": to_phone_e164.lstrip("+"),
            "type": "template",
            "template": {
                "name": template_name,
                "language": {"code": "en"},
                "components": [
                    {
                        "type": "body",
                        "parameters": [{"type": "text", "text": p} for p in body_params],
                    }
                ],
            },
        }
        resp = httpx.post(
            url,
            headers={"Authorization": f"Bearer {settings.whatsapp_api_token}"},
            json=payload,
            timeout=15.0,
        )
        if resp.status_code >= 400:
            raise bad_request("WHATSAPP_SEND_FAILED", f"Meta API error {resp.status_code}: {resp.text}")
        return resp.json()


class WhatsAppService:
    def __init__(self, store: DocumentStore, transport: WhatsAppTransport | None = None) -> None:
        self._store = store
        self._transport = transport or MetaWhatsAppCloudTransport()

    @staticmethod
    def verify_webhook_signature(raw_body: bytes, signature_header: str | None, app_secret: str) -> bool:
        if not app_secret:
            return False
        if not signature_header or not signature_header.startswith("sha256="):
            return False
        expected = "sha256=" + hmac.new(app_secret.encode("utf-8"), raw_body, hashlib.sha256).hexdigest()
        return hmac.compare_digest(expected, signature_header)

    def link_account(self, uid: str, phone_e164: str, consent_given: bool) -> dict[str, Any]:
        if not consent_given:
            raise bad_request("CONSENT_REQUIRED", "Explicit user opt-in consent is required for WhatsApp notifications.")
        now = utc_now().isoformat()
        doc = {
            "uid": uid,
            "platform": "WHATSAPP",
            "external_id": phone_e164,
            "consent_given": True,
            "opted_out_at": None,
            "verified_at": now,
            "updated_at": now,
        }
        self._store.set_doc(f"messaging_account_links/wa_{uid}", doc)
        return doc

    def opt_out_by_phone(self, phone_e164: str) -> bool:
        links = self._store.query_collection(
            "messaging_account_links",
            filters=[("platform", "==", "WHATSAPP"), ("external_id", "==", phone_e164)],
            limit=5,
        )
        if not links:
            return False
        now = utc_now().isoformat()
        for link in links:
            self._store.set_doc(
                f"messaging_account_links/wa_{link['uid']}",
                {"opted_out_at": now, "consent_given": False, "updated_at": now},
                merge=True,
            )
        return True

    def send_individual_reminder(self, uid: str, template_name: str, body_params: list[str]) -> dict[str, Any]:
        link = self._store.get_doc(f"messaging_account_links/wa_{uid}")
        if not link or not link.get("consent_given") or link.get("opted_out_at"):
            raise forbidden("WHATSAPP_OPTED_OUT", "User has not consented or has opted out of WhatsApp.")
        return self._transport.send_template_message(link["external_id"], template_name, body_params)
