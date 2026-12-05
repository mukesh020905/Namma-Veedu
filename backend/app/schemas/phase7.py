from __future__ import annotations

from typing import Any
from pydantic import BaseModel, Field


class AiChatRequest(BaseModel):
    message: str = Field(min_length=1, max_length=1500)
    conversation_id: str | None = None


class AiActionPreview(BaseModel):
    action_id: str
    tool_name: str
    parameters: dict[str, Any]
    preview_summary: str
    requires_confirmation: bool
    status: str


class AiActionPreviewRequest(BaseModel):
    tool_name: str = Field(min_length=2, max_length=64)
    parameters: dict[str, Any] = Field(default_factory=dict)
    conversation_id: str | None = None


class AiActionDecisionRequest(BaseModel):
    action_id: str = Field(min_length=1, max_length=120)


class ReceiptParseRequest(BaseModel):
    ocr_text: str = Field(min_length=3, max_length=6000)
