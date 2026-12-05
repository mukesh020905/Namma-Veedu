from __future__ import annotations

import hashlib
import io
import time
import uuid
from typing import Any, Protocol
from urllib.parse import urlencode

from app.core.config import settings
from app.core.errors import AppError, bad_request, forbidden, not_found
from app.core.firebase import DocumentStore, utc_now

DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
DRIVE_ROOT_FOLDER_NAME = "NAMBA_VEEDU"
DRIVE_SUBFOLDERS = (
    "Receipts",
    "Monthly_Reports",
    "Maintenance_Photos",
    "Attachments",
    "Backups",
)
EXTENDED_DRIVE_FOLDERS = (
    "Receipts",
    "Bills/Rent",
    "Bills/Electricity",
    "Bills/Internet",
    "Reports/Monthly",
    "Reports/Annual",
    "Documents",
    "Backups",
    "Monthly_Reports",
    "Maintenance_Photos",
    "Attachments",
)
ALLOWED_MIME_TYPES = {
    "image/jpeg",
    "image/png",
    "image/webp",
    "application/pdf",
    "text/csv",
    "application/json",
}


class DriveApiTransport(Protocol):
    def ensure_folder(self, access_token: str, name: str, parent_id: str | None = None) -> str:
        ...

    def upload_file(
        self,
        access_token: str,
        folder_id: str,
        filename: str,
        mime_type: str,
        content: bytes,
    ) -> dict[str, Any]:
        ...

    def get_file_metadata(self, access_token: str, file_id: str) -> dict[str, Any]:
        ...

    def download_file(self, access_token: str, file_id: str) -> bytes:
        ...

    def exchange_code(self, code: str) -> dict[str, Any]:
        ...


class GoogleDriveApiV3Transport:
    """Live Google Drive API v3 transport using google-api-python-client & OAuth 2.0."""

    def _service(self, access_token: str):
        from google.oauth2.credentials import Credentials
        from googleapiclient.discovery import build

        creds = Credentials(token=access_token)
        return build("drive", "v3", credentials=creds, cache_discovery=False)

    def exchange_code(self, code: str) -> dict[str, Any]:
        import httpx

        resp = httpx.post(
            "https://oauth2.googleapis.com/token",
            data={
                "code": code,
                "client_id": settings.google_oauth_client_id,
                "client_secret": settings.google_oauth_client_secret,
                "redirect_uri": settings.google_oauth_redirect_uri,
                "grant_type": "authorization_code",
            },
            timeout=20.0,
        )
        if resp.status_code != 200:
            raise bad_request("DRIVE_OAUTH_FAILED", f"Google OAuth token exchange failed: {resp.text}")
        return resp.json()

    def ensure_folder(self, access_token: str, name: str, parent_id: str | None = None) -> str:
        svc = self._service(access_token)
        query = f"name='{name}' and mimeType='application/vnd.google-apps.folder' and trashed=false"
        if parent_id:
            query += f" and '{parent_id}' in parents"
        existing = svc.files().list(q=query, fields="files(id, name)", pageSize=1).execute().get("files", [])
        if existing:
            return existing[0]["id"]
        meta: dict[str, Any] = {
            "name": name,
            "mimeType": "application/vnd.google-apps.folder",
        }
        if parent_id:
            meta["parents"] = [parent_id]
        created = svc.files().create(body=meta, fields="id").execute()
        return created["id"]

    def upload_file(
        self,
        access_token: str,
        folder_id: str,
        filename: str,
        mime_type: str,
        content: bytes,
    ) -> dict[str, Any]:
        from googleapiclient.http import MediaIoBaseUpload

        svc = self._service(access_token)
        media = MediaIoBaseUpload(io.BytesIO(content), mimetype=mime_type, resumable=False)
        meta = {"name": filename, "parents": [folder_id]}
        created = svc.files().create(
            body=meta,
            media_body=media,
            fields="id, name, mimeType, size, webViewLink",
        ).execute()
        return created

    def get_file_metadata(self, access_token: str, file_id: str) -> dict[str, Any]:
        svc = self._service(access_token)
        return svc.files().get(fileId=file_id, fields="id, name, mimeType, size, parents").execute()

    def download_file(self, access_token: str, file_id: str) -> bytes:
        svc = self._service(access_token)
        return svc.files().get_media(fileId=file_id).execute()


class GoogleDriveService:
    def __init__(self, store: DocumentStore, transport: DriveApiTransport | None = None) -> None:
        self._store = store
        self._transport = transport or GoogleDriveApiV3Transport()

    def build_oauth_url(self, uid: str) -> str:
        if not settings.google_oauth_client_id:
            raise bad_request(
                "DRIVE_NOT_CONFIGURED",
                "Google Drive OAuth client ID is not configured in backend .env.",
            )
        params = urlencode(
            {
                "client_id": settings.google_oauth_client_id,
                "redirect_uri": settings.google_oauth_redirect_uri,
                "response_type": "code",
                "scope": DRIVE_FILE_SCOPE,
                "access_type": "offline",
                "prompt": "consent",
                "state": uid,
            }
        )
        return f"https://accounts.google.com/o/oauth2/v2/auth?{params}"

    def link_account(self, uid: str, code: str) -> dict[str, Any]:
        token_data = self._transport.exchange_code(code)
        access_token = token_data["access_token"]
        root_id = self._transport.ensure_folder(access_token, DRIVE_ROOT_FOLDER_NAME)
        subfolders = {
            name: self._transport.ensure_folder(access_token, name, parent_id=root_id)
            for name in DRIVE_SUBFOLDERS
        }
        now = utc_now().isoformat()
        self._store.set_doc(
            f"user_oauth_tokens/{uid}",
            {
                "uid": uid,
                "access_token": access_token,
                "refresh_token": token_data.get("refresh_token"),
                "scope": DRIVE_FILE_SCOPE,
                "root_folder_id": root_id,
                "subfolders": subfolders,
                "updated_at": now,
            },
        )
        self._store.set_doc(
            f"users/{uid}",
            {"drive_linked": True, "drive_root_folder_id": root_id, "updated_at": now},
            merge=True,
        )
        return {"drive_linked": True, "root_folder_id": root_id, "subfolders": subfolders}

    def unlink_account(self, uid: str) -> dict[str, Any]:
        self._store.delete_doc(f"user_oauth_tokens/{uid}")
        self._store.set_doc(
            f"users/{uid}",
            {"drive_linked": False, "drive_root_folder_id": None, "updated_at": utc_now().isoformat()},
            merge=True,
        )
        return {"drive_linked": False}

    def get_drive_status(self, uid: str) -> dict[str, Any]:
        token_doc = self._store.get_doc(f"user_oauth_tokens/{uid}")
        user_doc = self._store.get_doc(f"users/{uid}") or {}
        return {
            "drive_linked": bool(token_doc and user_doc.get("drive_linked", True)),
            "scope": token_doc.get("scope") if token_doc else None,
            "root_folder_id": token_doc.get("root_folder_id") if token_doc else None,
            "updated_at": token_doc.get("updated_at") if token_doc else None,
            "oauth_configured": bool(settings.google_oauth_client_id),
        }

    def ensure_household_folder_tree(self, uid: str, household_id: str) -> dict[str, str]:
        cached = self._store.get_doc(f"households/{household_id}/drive_folders/structure")
        if cached and cached.get("folders"):
            return dict(cached["folders"])
        token_doc = self._store.get_doc(f"user_oauth_tokens/{uid}")
        if not token_doc:
            raise forbidden("DRIVE_NOT_LINKED", "Link your Google Drive account via OAuth 2.0 before creating folders.")
        tok = token_doc["access_token"]
        root_id = token_doc["root_folder_id"]
        households_root = self._transport.ensure_folder(tok, "Households", parent_id=root_id)
        hh_folder = self._transport.ensure_folder(tok, household_id, parent_id=households_root)
        bills_folder = self._transport.ensure_folder(tok, "Bills", parent_id=hh_folder)
        reports_folder = self._transport.ensure_folder(tok, "Reports", parent_id=hh_folder)
        personal_root = self._transport.ensure_folder(tok, "Personal", parent_id=root_id)
        personal_user = self._transport.ensure_folder(tok, uid, parent_id=personal_root)
        folders = {
            "Households": households_root,
            "HouseholdRoot": hh_folder,
            "Receipts": self._transport.ensure_folder(tok, "Receipts", parent_id=hh_folder),
            "Bills/Rent": self._transport.ensure_folder(tok, "Rent", parent_id=bills_folder),
            "Bills/Electricity": self._transport.ensure_folder(tok, "Electricity", parent_id=bills_folder),
            "Bills/Internet": self._transport.ensure_folder(tok, "Internet", parent_id=bills_folder),
            "Reports/Monthly": self._transport.ensure_folder(tok, "Monthly", parent_id=reports_folder),
            "Reports/Annual": self._transport.ensure_folder(tok, "Annual", parent_id=reports_folder),
            "Documents": self._transport.ensure_folder(tok, "Documents", parent_id=hh_folder),
            "Backups": self._transport.ensure_folder(tok, "Backups", parent_id=hh_folder),
            "Personal": personal_user,
        }
        self._store.set_doc(
            f"households/{household_id}/drive_folders/structure",
            {"household_id": household_id, "owner_uid": uid, "folders": folders, "updated_at": utc_now().isoformat()},
        )
        return folders

    def list_household_files(self, household_id: str, subfolder: str | None = None) -> list[dict[str, Any]]:
        docs = self._store.query_collection(f"households/{household_id}/receipt_metadata")
        if subfolder:
            docs = [d for d in docs if d.get("drive_folder") == subfolder]
        return sorted(docs, key=lambda d: d.get("created_at", ""), reverse=True)

    def revoke_member_access(self, household_id: str, target_uid: str) -> int:
        docs = self._store.query_collection(f"households/{household_id}/receipt_metadata")
        revoked = 0
        now = utc_now().isoformat()
        for doc in docs:
            if doc.get("uploaded_by_uid") == target_uid:
                self._store.set_doc(
                    f"households/{household_id}/receipt_metadata/{doc['id']}",
                    {**doc, "uploader_removed": True, "updated_at": now},
                    merge=True,
                )
                revoked += 1
        return revoked

    def upload_household_file(
        self,
        uid: str,
        household_id: str,
        subfolder: str,
        filename: str,
        mime_type: str,
        content: bytes,
    ) -> dict[str, Any]:
        if subfolder not in EXTENDED_DRIVE_FOLDERS:
            raise bad_request("INVALID_FOLDER", f"Subfolder must be one of: {', '.join(EXTENDED_DRIVE_FOLDERS)}")
        if mime_type not in ALLOWED_MIME_TYPES:
            raise bad_request("UNSUPPORTED_FILE_TYPE", f"Unsupported MIME type: {mime_type}")
        if not content or len(content) > settings.drive_max_file_size_bytes:
            raise bad_request("INVALID_FILE_SIZE", "File is empty or exceeds 10 MB limit.")

        token_doc = self._store.get_doc(f"user_oauth_tokens/{uid}")
        if not token_doc:
            raise forbidden("DRIVE_NOT_LINKED", "Link your Google Drive account via OAuth 2.0 before uploading.")

        sha256 = hashlib.sha256(content).hexdigest()
        existing = self._store.query_collection(f"households/{household_id}/receipt_metadata")
        for item in existing:
            if item.get("sha256") == sha256 and item.get("drive_folder") == subfolder:
                return item

        folder_id = token_doc.get("subfolders", {}).get(subfolder)
        if not folder_id:
            tree = self.ensure_household_folder_tree(uid, household_id)
            folder_id = tree.get(subfolder) or tree["Documents"]

        last_exc: Exception | None = None
        uploaded: dict[str, Any] | None = None
        for attempt in range(3):
            try:
                uploaded = self._transport.upload_file(
                    access_token=token_doc["access_token"],
                    folder_id=folder_id,
                    filename=filename,
                    mime_type=mime_type,
                    content=content,
                )
                break
            except Exception as exc:
                last_exc = exc
                msg = str(exc).lower()
                if "401" in msg or "invalid_grant" in msg or "unauthorized" in msg:
                    raise AppError(401, "DRIVE_TOKEN_EXPIRED", "Google Drive authorization expired or was revoked. Reconnect Drive.") from exc
                time.sleep(0.05 * (2**attempt))

        if uploaded is None:
            raise bad_request("DRIVE_UPLOAD_FAILED", f"Upload failed after retries: {type(last_exc).__name__}")

        record_id = str(uuid.uuid4())
        now = utc_now().isoformat()
        metadata = {
            "id": record_id,
            "household_id": household_id,
            "uploaded_by_uid": uid,
            "drive_file_id": uploaded["id"],
            "drive_folder_id": folder_id,
            "drive_folder": subfolder,
            "filename": uploaded.get("name", filename),
            "mime_type": mime_type,
            "file_size_bytes": len(content),
            "sha256": sha256,
            "sync_status": "SYNCED",
            "is_public": False,
            "created_at": now,
        }
        self._store.set_doc(f"households/{household_id}/receipt_metadata/{record_id}", metadata)
        return metadata

    def get_file_metadata(self, uid: str, household_id: str, record_id: str) -> dict[str, Any]:
        doc = self._store.get_doc(f"households/{household_id}/receipt_metadata/{record_id}")
        if not doc:
            raise not_found("FILE_NOT_FOUND", "File metadata not found.")
        return doc

    def download_household_file(self, uid: str, household_id: str, record_id: str) -> tuple[dict[str, Any], bytes]:
        doc = self.get_file_metadata(uid, household_id, record_id)
        token_doc = self._store.get_doc(f"user_oauth_tokens/{doc['uploaded_by_uid']}")
        if not token_doc:
            raise forbidden("DRIVE_NOT_LINKED", "Uploader's Google Drive link is unavailable.")
        content = self._transport.download_file(token_doc["access_token"], doc["drive_file_id"])
        return doc, content
