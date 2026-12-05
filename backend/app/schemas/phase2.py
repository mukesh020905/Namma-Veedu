from __future__ import annotations

from typing import Literal
from pydantic import BaseModel, Field


class UserProfileUpdate(BaseModel):
    display_name: str | None = Field(default=None, min_length=1, max_length=80)
    phone: str | None = Field(default=None, max_length=20)
    preferred_language: Literal["en", "ta", "tanglish"] | None = None
    active_household_id: str | None = None


class HouseholdCreateRequest(BaseModel):
    name: str = Field(min_length=2, max_length=80)
    address: str | None = Field(default=None, max_length=200)


class HouseholdUpdateRequest(BaseModel):
    name: str | None = Field(default=None, min_length=2, max_length=80)
    address: str | None = Field(default=None, max_length=200)


class HouseholdSettingsUpdate(BaseModel):
    house_rules: str | None = Field(default=None, max_length=2000)
    playful_copy_enabled: bool | None = None
    breakfast_cutoff: str | None = None
    lunch_cutoff: str | None = None
    dinner_cutoff: str | None = None


class JoinHouseholdRequest(BaseModel):
    invitation_code: str = Field(min_length=6, max_length=16)


class InvitationCreateRequest(BaseModel):
    max_uses: int = Field(default=5, ge=1, le=50)
    expires_in_hours: int = Field(default=72, ge=1, le=720)


class MemberRoleUpdateRequest(BaseModel):
    role: Literal["ADMIN", "MEMBER"]


class DriveOAuthCallbackRequest(BaseModel):
    code: str = Field(min_length=1)
    state: str | None = None


class TransferOwnershipRequest(BaseModel):
    new_owner_uid: str = Field(min_length=1)
