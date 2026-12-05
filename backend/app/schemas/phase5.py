from __future__ import annotations

from typing import Literal
from pydantic import BaseModel, Field

MessageType = Literal["TEXT", "IMAGE", "EXPENSE_REF", "TASK_REF"]


class DirectConversationRequest(BaseModel):
    target_uid: str = Field(min_length=1)


class MessageSendRequest(BaseModel):
    content: str = Field(min_length=1, max_length=2000)
    message_type: MessageType = "TEXT"
    attachment_url: str | None = None
    ref_entity_id: str | None = None


class DeviceTokenRegisterRequest(BaseModel):
    fcm_token: str = Field(min_length=8, max_length=512)
    platform: Literal["ANDROID"] = "ANDROID"
