from __future__ import annotations

from typing import Any
import pytest
from fastapi.testclient import TestClient
from starlette.websockets import WebSocketDisconnect

from app.core.firebase import InMemoryDocumentStore
from app.main import create_app
from tests.test_phase3_finance import FakeTokenVerifier


class MockFcmTransport:
    def __init__(self) -> None:
        self.sent: list[dict[str, Any]] = []

    def send_multicast(
        self,
        tokens: list[str],
        title: str,
        body: str,
        data: dict[str, str] | None = None,
    ) -> dict[str, Any]:
        self.sent.append({"tokens": list(tokens), "title": title, "body": body, "data": data or {}})
        return {"success_count": len(tokens), "failure_count": 0}


def setup_chat_house() -> tuple[TestClient, MockFcmTransport, str]:
    store = InMemoryDocumentStore()
    fcm = MockFcmTransport()
    app = create_app(token_verifier=FakeTokenVerifier(), store=store, fcm_transport=fcm)
    client = TestClient(app)

    hid = client.post("/api/v1/households", json={"name": "Chat Villa"}, headers={"Authorization": "Bearer tok-1"}).json()["data"]["id"]
    code = client.post(f"/api/v1/households/{hid}/invitations", json={"max_uses": 5}, headers={"Authorization": "Bearer tok-1"}).json()["data"]["code"]
    for tok, uid in [("tok-2", "uid-2"), ("tok-3", "uid-3")]:
        client.post("/api/v1/households/join", json={"invitation_code": code}, headers={"Authorization": f"Bearer {tok}"})
        client.post(f"/api/v1/members/{uid}/approve", headers={"Authorization": "Bearer tok-1", "X-Household-Id": hid})
    return client, fcm, hid


def test_ac010_non_member_websocket_rejected():
    client, _, hid = setup_chat_house()
    with pytest.raises(WebSocketDisconnect) as exc:
        with client.websocket_connect(f"/ws/chat/{hid}?token=tok-out"):
            pass
    assert exc.value.code == 4403


def test_websocket_chat_broadcast_reconnect_unread_and_fcm_push():
    client, fcm, hid = setup_chat_house()
    h1 = {"Authorization": "Bearer tok-1", "X-Household-Id": hid}
    h2 = {"Authorization": "Bearer tok-2", "X-Household-Id": hid}

    # Register FCM token for uid-2 (offline)
    tok_resp = client.post("/api/v1/notifications/device-tokens", json={"fcm_token": "fcm-token-uid2-xyz"}, headers={"Authorization": "Bearer tok-2"})
    assert tok_resp.status_code == 200

    convs = client.get("/api/v1/conversations", headers=h1).json()["data"]
    group_id = convs[0]["id"]

    # Connect uid-1 via WebSocket, send message -> persisted + FCM sent to offline uid-2
    with client.websocket_connect(f"/ws/chat/{hid}?token=tok-1") as ws1:
        ws1.send_json({"conversation_id": group_id, "content": "Dinner ku chicken ready!"})
        event = ws1.receive_json()
        assert event["event"] == "new_message"
        assert event["data"]["content"] == "Dinner ku chicken ready!"

    assert len(fcm.sent) == 1
    assert "fcm-token-uid2-xyz" in fcm.sent[0]["tokens"]

    # Unread count for uid-2 is 1; reconnect & fetch history -> mark read -> unread resets to 0
    unread = client.get("/api/v1/conversations/unread", headers=h2).json()["data"]
    assert unread["total_unread"] == 1

    with client.websocket_connect(f"/ws/chat/{hid}?token=tok-2") as ws2:
        history = client.get(f"/api/v1/conversations/{group_id}/messages", headers=h2).json()["data"]
        assert len(history) == 1
        client.post(f"/api/v1/conversations/{group_id}/read", headers=h2)
        ws2.send_json({"conversation_id": group_id, "content": "Super macha, coming!"})
        ack = ws2.receive_json()
        assert ack["data"]["content"] == "Super macha, coming!"

    unread_after = client.get("/api/v1/conversations/unread", headers=h2).json()["data"]
    assert unread_after["total_unread"] == 0


def test_direct_conversation_isolation():
    client, _, hid = setup_chat_house()
    h1 = {"Authorization": "Bearer tok-1", "X-Household-Id": hid}
    h3 = {"Authorization": "Bearer tok-3", "X-Household-Id": hid}

    dm = client.post("/api/v1/conversations/direct", json={"target_uid": "uid-2"}, headers=h1).json()["data"]
    dm_id = dm["id"]

    # uid-3 is in the household, but NOT in the 1:1 DM between uid-1 and uid-2
    assert client.get(f"/api/v1/conversations/{dm_id}/messages", headers=h3).status_code == 403
