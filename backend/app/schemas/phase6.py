from __future__ import annotations

from typing import Literal
from pydantic import BaseModel, Field

NotificationChannel = Literal["IN_APP", "FCM", "WHATSAPP", "TELEGRAM", "EMAIL"]


class NotificationPreferencesUpdate(BaseModel):
    channels_config: dict[NotificationChannel, bool] | None = None
    quiet_hours_start: str | None = Field(default=None, pattern=r"^\d{2}:\d{2}$")
    quiet_hours_end: str | None = Field(default=None, pattern=r"^\d{2}:\d{2}$")
    timezone: str | None = Field(default=None, min_length=3, max_length=64)
    custom_reminder_times: dict[str, str] | None = None


class WhatsAppLinkRequest(BaseModel):
    phone_e164: str = Field(pattern=r"^\+[1-9]\d{7,14}$")
    consent_given: bool


class DispatchNotificationRequest(BaseModel):
    target_uid: str
    event_type: str
    entity_id: str
    title: str
    body: str
    bucket: str = "default"
    urgent: bool = False
