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
