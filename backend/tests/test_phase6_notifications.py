from __future__ import annotations

from datetime import datetime, timezone
import hashlib
import hmac
import json
from typing import Any
from fastapi.testclient import TestClient

from app.core.config import settings
from app.core.firebase import InMemoryDocumentStore
from app.main import create_app
from tests.test_phase3_finance import FakeTokenVerifier


class MockWhatsAppTransport:
    def __init__(self) -> None:
        self.sent: list[dict[str, Any]] = []

    def send_template_message(self, to_phone_e164: str, template_name: str, body_params: list[str]) -> dict[str, Any]:
        self.sent.append({"to": to_phone_e164, "template": template_name, "params": body_params})
        return {"messages": [{"id": f"wamid.{len(self.sent)}"}]}


class MockTelegramTransport:
    def __init__(self) -> None:
        self.sent: list[dict[str, Any]] = []

    def send_message(self, chat_id: str, text: str) -> dict[str, Any]:
        self.sent.append({"chat_id": chat_id, "text": text})
        return {"ok": True, "result": {"message_id": len(self.sent)}}


def setup_notif_app():
    store = InMemoryDocumentStore()
    wa = MockWhatsAppTransport()
    tg = MockTelegramTransport()
    app = create_app(
        token_verifier=FakeTokenVerifier(),
        store=store,
        whatsapp_transport=wa,
        telegram_transport=tg,
    )
    client = TestClient(app)
    hid = client.post("/api/v1/households", json={"name": "Notif House"}, headers={"Authorization": "Bearer tok-1"}).json()["data"]["id"]
    return client, store, wa, tg, hid


def test_ac011_notification_dispatch_delivery_tracking_and_duplicate_prevention():
    client, store, wa, _, hid = setup_notif_app()
    h1 = {"Authorization": "Bearer tok-1", "X-Household-Id": hid}

    # Link WhatsApp with explicit consent & enable WHATSAPP channel
    assert client.post(
        "/api/v1/settings/integrations/whatsapp/link",
        json={"phone_e164": "+919876543210", "consent_given": False},
        headers={"Authorization": "Bearer tok-1"},
    ).status_code == 400

    assert client.post(
        "/api/v1/settings/integrations/whatsapp/link",
        json={"phone_e164": "+919876543210", "consent_given": True},
        headers={"Authorization": "Bearer tok-1"},
    ).status_code == 200

    client.put(
        "/api/v1/settings/notifications",
        json={"channels_config": {"IN_APP": True, "FCM": False, "WHATSAPP": True}, "quiet_hours_start": "23:00", "quiet_hours_end": "06:00"},
        headers={"Authorization": "Bearer tok-1"},
    )

    # First dispatch succeeds and sends WhatsApp
    r1 = client.post(
        "/api/v1/notifications/dispatch",
        headers=h1,
        json={"target_uid": "uid-1", "event_type": "RENT_DUE", "entity_id": "rent-dec", "title": "Rent Due", "body": "Pay Rs. 5500", "bucket": "2026-12-05", "urgent": True},
    )
    assert r1.status_code == 200
    assert r1.json()["data"]["skipped_duplicate"] is False
    assert len(wa.sent) == 1
    assert len(store.query_collection("notification_deliveries")) >= 2

    # Second dispatch with same event/entity/bucket is prevented as duplicate
    r2 = client.post(
        "/api/v1/notifications/dispatch",
        headers=h1,
        json={"target_uid": "uid-1", "event_type": "RENT_DUE", "entity_id": "rent-dec", "title": "Rent Due", "body": "Pay Rs. 5500", "bucket": "2026-12-05", "urgent": True},
    )
    assert r2.status_code == 200
    assert r2.json()["data"]["skipped_duplicate"] is True
    assert len(wa.sent) == 1


def test_whatsapp_webhook_signature_verification_and_opt_out(monkeypatch):
    client, _, wa, _, hid = setup_notif_app()
    monkeypatch.setattr(settings, "whatsapp_app_secret", "test-wa-secret")
    monkeypatch.setattr(settings, "whatsapp_verify_token", "verify-123")

    # GET verification
    assert client.get("/api/v1/webhooks/whatsapp?hub.mode=subscribe&hub.verify_token=bad&hub.challenge=999").status_code == 403
    ok = client.get("/api/v1/webhooks/whatsapp?hub.mode=subscribe&hub.verify_token=verify-123&hub.challenge=999")
    assert ok.status_code == 200 and ok.text == "999"

    # Link user first
    client.post(
        "/api/v1/settings/integrations/whatsapp/link",
        json={"phone_e164": "+919876543210", "consent_given": True},
        headers={"Authorization": "Bearer tok-1"},
    )

    body_bytes = json.dumps({
        "entry": [{"changes": [{"value": {"messages": [{"from": "919876543210", "text": {"body": "STOP"}}]}}]}]
    }).encode("utf-8")

    # Bad signature rejected 403
    assert client.post("/api/v1/webhooks/whatsapp", content=body_bytes, headers={"X-Hub-Signature-256": "sha256=bad"}).status_code == 403

    sig = "sha256=" + hmac.new(b"test-wa-secret", body_bytes, hashlib.sha256).hexdigest()
    resp = client.post("/api/v1/webhooks/whatsapp", content=body_bytes, headers={"X-Hub-Signature-256": sig})
    assert resp.status_code == 200

    # After STOP, outbound WhatsApp is blocked
    client.put("/api/v1/settings/notifications", json={"channels_config": {"WHATSAPP": True, "IN_APP": False, "FCM": False}}, headers={"Authorization": "Bearer tok-1"})
    d = client.post(
        "/api/v1/notifications/dispatch",
        headers={"Authorization": "Bearer tok-1", "X-Household-Id": hid},
        json={"target_uid": "uid-1", "event_type": "COOKING_REMINDER", "entity_id": "c1", "title": "Cook", "body": "Your turn", "urgent": True},
    ).json()["data"]
    assert d["deliveries"][0]["status"] == "FAILED"
    assert len(wa.sent) == 0


def test_telegram_secure_linking_webhook_secret_and_balance_command(monkeypatch):
    client, _, _, tg, _ = setup_notif_app()
    monkeypatch.setattr(settings, "telegram_webhook_secret", "tg-sec-456")

    code = client.post("/api/v1/settings/integrations/telegram/link-code", headers={"Authorization": "Bearer tok-1"}).json()["data"]["code"]

    # Bad secret rejected
    assert client.post("/api/v1/webhooks/telegram", json={"message": {"chat": {"id": 1001}, "text": f"/start {code}"}}, headers={"X-Telegram-Bot-Api-Secret-Token": "wrong"}).status_code == 403

    # Link via /start <code>
    r_link = client.post(
        "/api/v1/webhooks/telegram",
        json={"message": {"chat": {"id": 1001}, "text": f"/start {code}"}},
        headers={"X-Telegram-Bot-Api-Secret-Token": "tg-sec-456"},
    )
    assert r_link.status_code == 200
    assert r_link.json()["linked_uid"] == "uid-1"

    # Execute /balance command
    r_bal = client.post(
        "/api/v1/webhooks/telegram",
        json={"message": {"chat": {"id": 1001}, "text": "/balance"}},
        headers={"X-Telegram-Bot-Api-Secret-Token": "tg-sec-456"},
    )
    assert r_bal.status_code == 200
    assert any("Rs. 0.00" in m["text"] for m in tg.sent)


def test_quiet_hours_defers_non_urgent_external_notifications():
    from app.services.notification_service import NotificationService

    pref = {"timezone": "Asia/Kolkata", "quiet_hours_start": "22:30", "quiet_hours_end": "07:00"}
    # 18:00 UTC == 23:30 IST (inside quiet hours)
    assert NotificationService.is_in_quiet_hours(pref, datetime(2026, 12, 5, 18, 0, tzinfo=timezone.utc)) is True
    # 06:00 UTC == 11:30 IST (outside quiet hours)
    assert NotificationService.is_in_quiet_hours(pref, datetime(2026, 12, 5, 6, 0, tzinfo=timezone.utc)) is False
