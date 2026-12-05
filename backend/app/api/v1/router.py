from __future__ import annotations

from fastapi import APIRouter, Depends, File, Form, Header, Response, UploadFile

from app.core.security import AuthenticatedUser, get_current_user
from app.integrations.google_drive import GoogleDriveService
from app.schemas.phase2 import (
    DriveOAuthCallbackRequest,
    HouseholdCreateRequest,
    HouseholdSettingsUpdate,
    HouseholdUpdateRequest,
    InvitationCreateRequest,
    JoinHouseholdRequest,
    MemberRoleUpdateRequest,
    UserProfileUpdate,
)
from app.services.household_service import HouseholdService

router = APIRouter(prefix="/api/v1")


def get_household_service() -> HouseholdService:
    raise RuntimeError("HouseholdService dependency not wired.")


def get_drive_service() -> GoogleDriveService:
    raise RuntimeError("GoogleDriveService dependency not wired.")


@router.post("/auth/session")
def sync_session(
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdService = Depends(get_household_service),
):
    profile = svc.sync_user_session(user)
    households = svc.list_user_households(user.uid)
    return {"success": True, "data": {"user": profile, "households": households}}


@router.get("/users/me")
def get_me(
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdService = Depends(get_household_service),
):
    return {"success": True, "data": svc.get_user_profile(user.uid)}


@router.patch("/users/me")
def update_me(
    body: UserProfileUpdate,
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdService = Depends(get_household_service),
):
    return {"success": True, "data": svc.update_user_profile(user.uid, body)}


@router.post("/households")
def create_household(
    body: HouseholdCreateRequest,
    x_idempotency_key: str | None = Header(default=None),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdService = Depends(get_household_service),
):
    data = svc.create_household(user, body, idempotency_key=x_idempotency_key)
    return {"success": True, "data": data}


@router.get("/households")
def list_households(
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdService = Depends(get_household_service),
):
    return {"success": True, "data": svc.list_user_households(user.uid)}


@router.get("/households/{household_id}")
def get_household(
    household_id: str,
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdService = Depends(get_household_service),
):
    return {"success": True, "data": svc.get_household(household_id, user.uid)}


@router.patch("/households/{household_id}")
def update_household(
    household_id: str,
    body: HouseholdUpdateRequest,
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdService = Depends(get_household_service),
):
    return {"success": True, "data": svc.update_household(household_id, user.uid, body)}


@router.patch("/households/{household_id}/settings")
def update_household_settings(
    household_id: str,
    body: HouseholdSettingsUpdate,
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdService = Depends(get_household_service),
):
    return {"success": True, "data": svc.update_settings(household_id, user.uid, body)}


@router.post("/households/{household_id}/invitations")
def create_invitation(
    household_id: str,
    body: InvitationCreateRequest,
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdService = Depends(get_household_service),
):
    return {"success": True, "data": svc.create_invitation(household_id, user.uid, body)}


@router.post("/households/join")
def join_household(
    body: JoinHouseholdRequest,
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdService = Depends(get_household_service),
):
    return {"success": True, "data": svc.join_household(user, body.invitation_code)}


@router.get("/members")
def list_members(
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdService = Depends(get_household_service),
):
    return {"success": True, "data": svc.list_members(x_household_id, user.uid)}


@router.post("/members/{target_uid}/approve")
def approve_member(
    target_uid: str,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdService = Depends(get_household_service),
):
    return {"success": True, "data": svc.approve_member(x_household_id, user.uid, target_uid)}


@router.patch("/members/{target_uid}/role")
def update_member_role(
    target_uid: str,
    body: MemberRoleUpdateRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdService = Depends(get_household_service),
):
    return {"success": True, "data": svc.update_member_role(x_household_id, user.uid, target_uid, body.role)}


@router.delete("/members/{target_uid}")
def remove_member(
    target_uid: str,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdService = Depends(get_household_service),
):
    return {"success": True, "data": svc.remove_member(x_household_id, user.uid, target_uid)}


# Google Drive API v3 Endpoints
@router.get("/drive/oauth/url")
def get_drive_oauth_url(
    user: AuthenticatedUser = Depends(get_current_user),
    drive: GoogleDriveService = Depends(get_drive_service),
):
    return {"success": True, "data": {"auth_url": drive.build_oauth_url(user.uid)}}


@router.post("/drive/oauth/callback")
def drive_oauth_callback(
    body: DriveOAuthCallbackRequest,
    user: AuthenticatedUser = Depends(get_current_user),
    drive: GoogleDriveService = Depends(get_drive_service),
):
    return {"success": True, "data": drive.link_account(user.uid, body.code)}


@router.delete("/drive/oauth/unlink")
def drive_oauth_unlink(
    user: AuthenticatedUser = Depends(get_current_user),
    drive: GoogleDriveService = Depends(get_drive_service),
):
    return {"success": True, "data": drive.unlink_account(user.uid)}


@router.post("/drive/upload")
async def drive_upload_file(
    x_household_id: str = Header(...),
    subfolder: str = Form("Receipts"),
    file: UploadFile = File(...),
    user: AuthenticatedUser = Depends(get_current_user),
    house_svc: HouseholdService = Depends(get_household_service),
    drive: GoogleDriveService = Depends(get_drive_service),
):
    house_svc.require_active_member(x_household_id, user.uid)
    content = await file.read()
    meta = drive.upload_household_file(
        uid=user.uid,
        household_id=x_household_id,
        subfolder=subfolder,
        filename=file.filename or "upload.bin",
        mime_type=file.content_type or "application/octet-stream",
        content=content,
    )
    return {"success": True, "data": meta}


@router.get("/drive/files/{record_id}")
def drive_file_metadata(
    record_id: str,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    house_svc: HouseholdService = Depends(get_household_service),
    drive: GoogleDriveService = Depends(get_drive_service),
):
    house_svc.require_active_member(x_household_id, user.uid)
    return {"success": True, "data": drive.get_file_metadata(user.uid, x_household_id, record_id)}


@router.get("/drive/files/{record_id}/download")
def drive_download_file(
    record_id: str,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    house_svc: HouseholdService = Depends(get_household_service),
    drive: GoogleDriveService = Depends(get_drive_service),
):
    house_svc.require_active_member(x_household_id, user.uid)
    meta, content = drive.download_household_file(user.uid, x_household_id, record_id)
    return Response(
        content=content,
        media_type=meta["mime_type"],
        headers={"Content-Disposition": f'attachment; filename="{meta["filename"]}"'},
    )
