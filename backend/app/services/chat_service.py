from __future__ import annotations

import uuid
from typing import Any

from fastapi import WebSocket

from app.core.errors import bad_request, forbidden, not_found
from app.core.firebase import DocumentStore, utc_now
from app.integrations.fcm import FcmService
from app.schemas.phase5 import MessageSendRequest
from app.services.household_service import HouseholdService


class WebSocketConnectionManager:
    def __init__(self) -> None:
        self._rooms: dict[str, dict[str, list[WebSocket]]] = {}

    async def connect(self, household_id: str, uid: str, ws: WebSocket) -> None:
        await ws.accept()
        self._rooms.setdefault(household_id, {}).setdefault(uid, []).append(ws)

    def disconnect(self, household_id: str, uid: str, ws: WebSocket) -> None:
        sockets = self._rooms.get(household_id, {}).get(uid, [])
        if ws in sockets:
            sockets.remove(ws)
        if not sockets and household_id in self._rooms and uid in self._rooms[household_id]:
            self._rooms[household_id].pop(uid, None)

    def online_uids(self, household_id: str) -> set[str]:
        return set(self._rooms.get(household_id, {}).keys())

    async def broadcast_to_members(
        self,
        household_id: str,
        member_uids: list[str],
        payload: dict[str, Any],
    ) -> None:
        room = self._rooms.get(household_id, {})
        for uid in member_uids:
            for ws in list(room.get(uid, [])):
                try:
                    await ws.send_json(payload)
                except Exception:
                    self.disconnect(household_id, uid, ws)


class ChatService:
    def __init__(
        self,
        store: DocumentStore,
        house_svc: HouseholdService,
        fcm_svc: FcmService,
        ws_manager: WebSocketConnectionManager,
    ) -> None:
        self._store = store
        self._house = house_svc
        self._fcm = fcm_svc
        self._ws = ws_manager

    def ensure_group_conversation(self, household_id: str, uid: str) -> dict[str, Any]:
        household = self._house.require_active_member(household_id, uid)
        conv_id = f"group_{household_id}"
        existing = self._store.get_doc(f"households/{household_id}/conversations/{conv_id}")
        now = utc_now().isoformat()
        if existing:
            # Keep member_uids synced with active household members
            updated = {**existing, "member_uids": list(household.get("member_uids", []))}
            self._store.set_doc(f"households/{household_id}/conversations/{conv_id}", updated, merge=True)
            return updated
        doc = {
            "id": conv_id,
            "household_id": household_id,
            "type": "HOUSE_GROUP",
            "title": household.get("name", "House Group"),
            "member_uids": list(household.get("member_uids", [])),
            "last_message_at": now,
            "created_at": now,
        }
        self._store.set_doc(f"households/{household_id}/conversations/{conv_id}", doc)
        return doc

    def create_or_get_direct_conversation(self, household_id: str, uid: str, target_uid: str) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        self._house.require_active_member(household_id, target_uid)
        if uid == target_uid:
            raise bad_request("INVALID_DIRECT_CHAT", "Cannot open a direct chat with yourself.")
        pair = sorted([uid, target_uid])
        conv_id = f"dm_{pair[0]}_{pair[1]}"
        existing = self._store.get_doc(f"households/{household_id}/conversations/{conv_id}")
        if existing:
            return existing
        now = utc_now().isoformat()
        doc = {
            "id": conv_id,
            "household_id": household_id,
            "type": "DIRECT",
            "title": "Direct Chat",
            "member_uids": pair,
            "last_message_at": now,
            "created_at": now,
        }
        self._store.set_doc(f"households/{household_id}/conversations/{conv_id}", doc)
        return doc

    def list_conversations(self, household_id: str, uid: str) -> list[dict[str, Any]]:
        self._house.require_active_member(household_id, uid)
        self.ensure_group_conversation(household_id, uid)
        convs = self._store.query_collection(
            f"households/{household_id}/conversations",
            filters=[("member_uids", "array_contains", uid)],
            limit=50,
        )
        return convs

    def require_conversation_member(self, household_id: str, conv_id: str, uid: str) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        conv = self._store.get_doc(f"households/{household_id}/conversations/{conv_id}")
        if not conv:
            raise not_found("CONVERSATION_NOT_FOUND", "Conversation not found.")
        if uid not in conv.get("member_uids", []):
            raise forbidden("CONVERSATION_ACCESS_DENIED", "You are not a member of this conversation.")
        return conv

    async def send_message(
        self,
        household_id: str,
        conv_id: str,
        sender_uid: str,
        body: MessageSendRequest,
    ) -> dict[str, Any]:
        conv = self.require_conversation_member(household_id, conv_id, sender_uid)
        msg_id = str(uuid.uuid4())
        now = utc_now().isoformat()
        msg_doc = {
            "id": msg_id,
            "conversation_id": conv_id,
            "household_id": household_id,
            "sender_uid": sender_uid,
            "content": body.content,
            "message_type": body.message_type,
            "attachment_url": body.attachment_url,
            "ref_entity_id": body.ref_entity_id,
            "delivery_status": "SENT",
            "read_by_uids": [sender_uid],
            "created_at": now,
        }
        self._store.set_doc(f"households/{household_id}/conversations/{conv_id}/messages/{msg_id}", msg_doc)
        self._store.set_doc(
            f"households/{household_id}/conversations/{conv_id}",
            {"last_message_at": now},
            merge=True,
        )

        members = conv.get("member_uids", [])
        await self._ws.broadcast_to_members(
            household_id,
            members,
            {"event": "new_message", "data": msg_doc},
        )

        # Push notify offline recipients
        online = self._ws.online_uids(household_id)
        offline_recipients = [u for u in members if u != sender_uid and u not in online]
        if offline_recipients:
            self._fcm.send_to_users(
                offline_recipients,
                title=conv.get("title", "Namba Veedu Chat"),
                body=body.content[:100],
                data={"household_id": household_id, "conversation_id": conv_id, "message_id": msg_id},
            )
        return msg_doc

    def list_messages(self, household_id: str, conv_id: str, uid: str, limit: int = 50) -> list[dict[str, Any]]:
        self.require_conversation_member(household_id, conv_id, uid)
        msgs = self._store.query_collection(
            f"households/{household_id}/conversations/{conv_id}/messages",
            limit=limit,
        )
        return sorted(msgs, key=lambda m: m.get("created_at", ""))

    def mark_read(self, household_id: str, conv_id: str, uid: str) -> dict[str, Any]:
        self.require_conversation_member(household_id, conv_id, uid)
        msgs = self._store.query_collection(
            f"households/{household_id}/conversations/{conv_id}/messages",
            limit=200,
        )
        marked = 0
        for m in msgs:
            read_by = list(m.get("read_by_uids", []))
            if uid not in read_by:
                read_by.append(uid)
                self._store.set_doc(
                    f"households/{household_id}/conversations/{conv_id}/messages/{m['id']}",
                    {"read_by_uids": read_by, "delivery_status": "READ"},
                    merge=True,
                )
                marked += 1
        return {"conversation_id": conv_id, "marked_read_count": marked}

    def get_unread_counts(self, household_id: str, uid: str) -> dict[str, Any]:
        convs = self.list_conversations(household_id, uid)
        per_conv: dict[str, int] = {}
        total = 0
        for c in convs:
            cid = c["id"]
            msgs = self._store.query_collection(
                f"households/{household_id}/conversations/{cid}/messages",
                limit=200,
            )
            unread = sum(1 for m in msgs if uid not in m.get("read_by_uids", []))
            per_conv[cid] = unread
            total += unread
        return {"total_unread": total, "by_conversation": per_conv}
