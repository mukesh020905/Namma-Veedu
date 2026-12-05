from __future__ import annotations

from fastapi import APIRouter, Depends, Header, Query, WebSocket, WebSocketDisconnect

from app.core.firebase import FirebaseTokenVerifier
from app.core.security import AuthenticatedUser, get_current_user, get_token_verifier
from app.integrations.fcm import FcmService
from app.schemas.phase5 import DeviceTokenRegisterRequest, DirectConversationRequest, MessageSendRequest
from app.services.chat_service import ChatService, WebSocketConnectionManager
from app.services.household_service import HouseholdService

chat_router = APIRouter()


def get_chat_service() -> ChatService:
    raise RuntimeError("ChatService dependency not wired.")


def get_fcm_service() -> FcmService:
    raise RuntimeError("FcmService dependency not wired.")


def get_ws_manager() -> WebSocketConnectionManager:
    raise RuntimeError("WebSocketConnectionManager dependency not wired.")


def get_house_service_for_ws() -> HouseholdService:
    raise RuntimeError("HouseholdService dependency not wired.")


@chat_router.get("/api/v1/conversations")
def list_conversations(
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: ChatService = Depends(get_chat_service),
):
    return {"success": True, "data": svc.list_conversations(x_household_id, user.uid)}


@chat_router.post("/api/v1/conversations/direct")
def create_direct_conversation(
    body: DirectConversationRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: ChatService = Depends(get_chat_service),
):
    return {"success": True, "data": svc.create_or_get_direct_conversation(x_household_id, user.uid, body.target_uid)}


@chat_router.get("/api/v1/conversations/unread")
def get_unread_counts(
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: ChatService = Depends(get_chat_service),
):
    return {"success": True, "data": svc.get_unread_counts(x_household_id, user.uid)}


@chat_router.get("/api/v1/conversations/{conv_id}/messages")
def list_messages(
    conv_id: str,
    x_household_id: str = Header(...),
    limit: int = Query(default=50, ge=1, le=200),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: ChatService = Depends(get_chat_service),
):
    return {"success": True, "data": svc.list_messages(x_household_id, conv_id, user.uid, limit=limit)}


@chat_router.post("/api/v1/conversations/{conv_id}/messages")
async def send_message(
    conv_id: str,
    body: MessageSendRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: ChatService = Depends(get_chat_service),
):
    data = await svc.send_message(x_household_id, conv_id, user.uid, body)
    return {"success": True, "data": data}


@chat_router.post("/api/v1/conversations/{conv_id}/read")
def mark_read(
    conv_id: str,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: ChatService = Depends(get_chat_service),
):
    return {"success": True, "data": svc.mark_read(x_household_id, conv_id, user.uid)}


@chat_router.post("/api/v1/notifications/device-tokens")
def register_device_token(
    body: DeviceTokenRegisterRequest,
    user: AuthenticatedUser = Depends(get_current_user),
    fcm: FcmService = Depends(get_fcm_service),
):
    return {"success": True, "data": fcm.register_device_token(user.uid, body.fcm_token, body.platform)}


@chat_router.websocket("/ws/chat/{household_id}")
async def chat_websocket(
    websocket: WebSocket,
    household_id: str,
    token: str = Query(default=""),
    verifier: FirebaseTokenVerifier = Depends(get_token_verifier),
    house_svc: HouseholdService = Depends(get_house_service_for_ws),
    chat_svc: ChatService = Depends(get_chat_service),
    ws_mgr: WebSocketConnectionManager = Depends(get_ws_manager),
):
    if not token:
        await websocket.close(code=4401)
        return
    try:
        claims = verifier.verify_id_token(token)
        uid = claims.get("uid") or claims.get("sub")
        if not uid:
            await websocket.close(code=4401)
            return
        house_svc.require_active_member(household_id, uid)
    except Exception:
        await websocket.close(code=4403)
        return

    await ws_mgr.connect(household_id, uid, websocket)
    try:
        while True:
            payload = await websocket.receive_json()
            conv_id = payload.get("conversation_id")
            content = payload.get("content", "")
            if conv_id and content:
                await chat_svc.send_message(
                    household_id,
                    conv_id,
                    uid,
                    MessageSendRequest(
                        content=content,
                        message_type=payload.get("message_type", "TEXT"),
                        ref_entity_id=payload.get("ref_entity_id"),
                    ),
                )
    except WebSocketDisconnect:
        ws_mgr.disconnect(household_id, uid, websocket)
