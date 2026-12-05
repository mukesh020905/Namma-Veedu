from __future__ import annotations

from fastapi import APIRouter, Depends, File, Header, UploadFile

from app.ai.multimodal_service import MultimodalAiService
from app.ai.veedu_ai_service import VeeduAiService
from app.core.security import AuthenticatedUser, get_current_user
from app.schemas.phase7 import (
    AiActionDecisionRequest,
    AiActionPreviewRequest,
    AiChatRequest,
    ReceiptParseRequest,
)
from app.schemas.phase8 import ReceiptConfirmRequest, RecipeSuggestRequest

ai_router = APIRouter(prefix="/api/v1")


def get_veedu_ai_service() -> VeeduAiService:
    raise RuntimeError("VeeduAiService dependency not wired.")


def get_multimodal_service() -> MultimodalAiService:
    raise RuntimeError("MultimodalAiService dependency not wired.")


@ai_router.get("/ai/status")
def ai_status(
    svc: VeeduAiService = Depends(get_veedu_ai_service),
):
    return {"success": True, "data": svc.get_status()}


@ai_router.post("/ai/chat")
def ai_chat(
    body: AiChatRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: VeeduAiService = Depends(get_veedu_ai_service),
):
    return {"success": True, "data": svc.chat(x_household_id, user, body.message, body.conversation_id)}


@ai_router.post("/ai/actions/preview")
def preview_ai_action(
    body: AiActionPreviewRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: VeeduAiService = Depends(get_veedu_ai_service),
):
    return {"success": True, "data": svc.preview_action(x_household_id, user, body.tool_name, body.parameters, body.conversation_id)}


@ai_router.post("/ai/actions/confirm")
def confirm_ai_action_body(
    body: AiActionDecisionRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: VeeduAiService = Depends(get_veedu_ai_service),
):
    return {"success": True, "data": svc.confirm_action(x_household_id, body.action_id, user)}


@ai_router.post("/ai/actions/cancel")
def cancel_ai_action_body(
    body: AiActionDecisionRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: VeeduAiService = Depends(get_veedu_ai_service),
):
    return {"success": True, "data": svc.reject_action(x_household_id, body.action_id, user)}


@ai_router.post("/ai/receipt/parse")
def parse_receipt_text(
    body: ReceiptParseRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: VeeduAiService = Depends(get_veedu_ai_service),
):
    return {"success": True, "data": svc.parse_receipt_text(x_household_id, user, body.ocr_text)}


@ai_router.post("/ai/actions/{action_id}/confirm")
def confirm_ai_action(
    action_id: str,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: VeeduAiService = Depends(get_veedu_ai_service),
):
    return {"success": True, "data": svc.confirm_action(x_household_id, action_id, user)}


@ai_router.post("/ai/actions/{action_id}/reject")
def reject_ai_action(
    action_id: str,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: VeeduAiService = Depends(get_veedu_ai_service),
):
    return {"success": True, "data": svc.reject_action(x_household_id, action_id, user)}


@ai_router.post("/ai/voice")
async def ai_voice_transcribe(
    x_household_id: str = Header(...),
    file: UploadFile = File(...),
    user: AuthenticatedUser = Depends(get_current_user),
    mm: MultimodalAiService = Depends(get_multimodal_service),
):
    audio_bytes = await file.read()
    data = mm.transcribe_voice(x_household_id, user.uid, audio_bytes, file.content_type or "audio/wav")
    return {"success": True, "data": data}


@ai_router.post("/receipts/scan")
async def scan_receipt(
    x_household_id: str = Header(...),
    file: UploadFile = File(...),
    user: AuthenticatedUser = Depends(get_current_user),
    mm: MultimodalAiService = Depends(get_multimodal_service),
):
    image_bytes = await file.read()
    data = mm.scan_receipt(
        x_household_id,
        user.uid,
        file.filename or "receipt.jpg",
        file.content_type or "image/jpeg",
        image_bytes,
    )
    return {"success": True, "data": data}


@ai_router.post("/receipts/{receipt_id}/confirm")
def confirm_receipt(
    receipt_id: str,
    body: ReceiptConfirmRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    mm: MultimodalAiService = Depends(get_multimodal_service),
):
    return {"success": True, "data": mm.confirm_receipt_expense(x_household_id, receipt_id, user, body)}


@ai_router.post("/ai/recipes/suggest")
def suggest_recipes(
    body: RecipeSuggestRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    mm: MultimodalAiService = Depends(get_multimodal_service),
):
    return {"success": True, "data": mm.suggest_recipes(x_household_id, user.uid, body)}
