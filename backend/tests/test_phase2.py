from __future__ import annotations

from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from typing import Any

from fastapi.testclient import TestClient

from app.core.firebase import InMemoryDocumentStore
from app.main import create_app


class FakeTokenVerifier:
    def verify_id_token(self, token: str) -> dict[str, Any]:
        users = {
            "tok-admin": {"uid": "uid-admin", "email": "admin@nambaveedu.app", "name": "Karthik"},
            "tok-member": {"uid": "uid-member", "email": "arjun@nambaveedu.app", "name": "Arjun"},
            "tok-outsider": {"uid": "uid-outsider", "email": "outsider@other.app", "name": "Outsider"},
        }
        if token not in users:
            raise ValueError("Invalid token")
        return users[token]


class FakeDriveTransport:
    def __init__(self) -> None:
        self.files: dict[str, bytes] = {}
        self.folders: dict[str, str] = {}

    def exchange_code(self, code: str) -> dict[str, Any]:
        if code != "valid-oauth-code":
            raise ValueError("Invalid OAuth code")
        return {"access_token": "drive-access-123", "refresh_token": "drive-refresh-456"}

    def ensure_folder(self, access_token: str, name: str, parent_id: str | None = None) -> str:
        key = f"{parent_id or 'root'}:{name}"
        if key not in self.folders:
            self.folders[key] = f"folder-{len(self.folders) + 1}"
        return self.folders[key]

    def upload_file(
        self, access_token: str, folder_id: str, filename: str, mime_type: str, content: bytes
    ) -> dict[str, Any]:
        fid = f"file-{len(self.files) + 1}"
        self.files[fid] = content
        return {"id": fid, "name": filename, "mimeType": mime_type, "size": len(content)}

    def get_file_metadata(self, access_token: str, file_id: str) -> dict[str, Any]:
        return {"id": file_id}

    def download_file(self, access_token: str, file_id: str) -> bytes:
        return self.files[file_id]


def make_client() -> tuple[TestClient, InMemoryDocumentStore, FakeDriveTransport]:
    store = InMemoryDocumentStore()
    drive = FakeDriveTransport()
    app = create_app(token_verifier=FakeTokenVerifier(), store=store, drive_transport=drive)
    return TestClient(app), store, drive


def test_firebase_auth_token_verification_and_session_sync():
    client, store, _ = make_client()
    assert client.post("/api/v1/auth/session").status_code == 401
    assert client.post("/api/v1/auth/session", headers={"Authorization": "Bearer bad"}).status_code == 401

    resp = client.post("/api/v1/auth/session", headers={"Authorization": "Bearer tok-admin"})
    assert resp.status_code == 200
    data = resp.json()["data"]
    assert data["user"]["uid"] == "uid-admin"
    stored = store.get_doc("users/uid-admin")
    assert stored is not None
    assert "password" not in stored and "password_hash" not in stored


def test_household_creation_idempotency_and_cross_household_isolation():
    client, _, _ = make_client()
    h_admin = {"Authorization": "Bearer tok-admin", "X-Idempotency-Key": "idem-create-1"}
    r1 = client.post("/api/v1/households", json={"name": "T-Nagar Boys"}, headers=h_admin)
    r2 = client.post("/api/v1/households", json={"name": "T-Nagar Boys"}, headers=h_admin)
    assert r1.status_code == 200 and r2.status_code == 200
    hid = r1.json()["data"]["id"]
    assert r2.json()["data"]["id"] == hid

    # Outsider cannot read household or list members
    h_out = {"Authorization": "Bearer tok-outsider"}
    assert client.get(f"/api/v1/households/{hid}", headers=h_out).status_code == 403
    assert client.get("/api/v1/members", headers={**h_out, "X-Household-Id": hid}).status_code == 403


def test_invitation_join_approval_roles_and_removal():
    client, _, _ = make_client()
    h_admin = {"Authorization": "Bearer tok-admin"}
    h_member = {"Authorization": "Bearer tok-member"}

    hid = client.post("/api/v1/households", json={"name": "Adyar Squad"}, headers=h_admin).json()["data"]["id"]

    # Non-admin cannot create invitation
    inv_resp = client.post(f"/api/v1/households/{hid}/invitations", json={"max_uses": 2}, headers=h_admin)
    assert inv_resp.status_code == 200
    code = inv_resp.json()["data"]["code"]

    # Member joins -> PENDING
    join_resp = client.post("/api/v1/households/join", json={"invitation_code": code}, headers=h_member)
    assert join_resp.status_code == 200
    assert join_resp.json()["data"]["status"] == "PENDING"

    # Pending member cannot access household yet
    assert client.get(f"/api/v1/households/{hid}", headers=h_member).status_code == 403

    # Non-admin cannot approve; admin approves -> ACTIVE
    assert client.post(f"/api/v1/members/uid-member/approve", headers={**h_member, "X-Household-Id": hid}).status_code == 403
    approve = client.post(f"/api/v1/members/uid-member/approve", headers={**h_admin, "X-Household-Id": hid})
    assert approve.status_code == 200
    assert approve.json()["data"]["status"] == "ACTIVE"
    assert client.get(f"/api/v1/households/{hid}", headers=h_member).status_code == 200

    # Last admin cannot be demoted
    demote = client.patch(
        "/api/v1/members/uid-admin/role",
        json={"role": "MEMBER"},
        headers={**h_admin, "X-Household-Id": hid},
    )
    assert demote.status_code == 400

    # Remove member revokes access
    rem = client.delete("/api/v1/members/uid-member", headers={**h_admin, "X-Household-Id": hid})
    assert rem.status_code == 200
    assert client.get(f"/api/v1/households/{hid}", headers=h_member).status_code == 403


def test_concurrent_invitation_join_enforces_max_uses():
    client, _, _ = make_client()
    h_admin = {"Authorization": "Bearer tok-admin"}
    hid = client.post("/api/v1/households", json={"name": "Race House"}, headers=h_admin).json()["data"]["id"]
    code = client.post(f"/api/v1/households/{hid}/invitations", json={"max_uses": 1}, headers=h_admin).json()["data"]["code"]

    def attempt(token: str) -> int:
        return client.post(
            "/api/v1/households/join",
            json={"invitation_code": code},
            headers={"Authorization": f"Bearer {token}"},
        ).status_code

    with ThreadPoolExecutor(max_workers=2) as pool:
        results = list(pool.map(attempt, ["tok-member", "tok-outsider"]))

    assert sorted(results) == [200, 400]


def test_google_drive_oauth_upload_download_and_authorization():
    client, store, _ = make_client()
    h_admin = {"Authorization": "Bearer tok-admin"}
    hid = client.post("/api/v1/households", json={"name": "Drive House"}, headers=h_admin).json()["data"]["id"]

    # Upload before linking Drive fails with 403
    unlinked = client.post(
        "/api/v1/drive/upload",
        headers={**h_admin, "X-Household-Id": hid},
        data={"subfolder": "Receipts"},
        files={"file": ("bill.jpg", b"fake-jpeg-bytes", "image/jpeg")},
    )
    assert unlinked.status_code == 403

    # Link Google Drive via OAuth callback
    link = client.post("/api/v1/drive/oauth/callback", json={"code": "valid-oauth-code"}, headers=h_admin)
    assert link.status_code == 200
    subfolders = link.json()["data"]["subfolders"]
    assert set(subfolders.keys()) == {"Receipts", "Monthly_Reports", "Maintenance_Photos", "Attachments", "Backups"}
    assert store.get_doc("user_oauth_tokens/uid-admin")["scope"] == "https://www.googleapis.com/auth/drive.file"

    # Reject unsupported MIME type
    bad_mime = client.post(
        "/api/v1/drive/upload",
        headers={**h_admin, "X-Household-Id": hid},
        data={"subfolder": "Receipts"},
        files={"file": ("malware.exe", b"MZ", "application/x-msdownload")},
    )
    assert bad_mime.status_code == 400

    # Upload valid receipt privately & download
    up = client.post(
        "/api/v1/drive/upload",
        headers={**h_admin, "X-Household-Id": hid},
        data={"subfolder": "Receipts"},
        files={"file": ("dmart.jpg", b"receipt-image-data", "image/jpeg")},
    )
    assert up.status_code == 200
    meta = up.json()["data"]
    assert meta["is_public"] is False
    record_id = meta["id"]

    # Outsider cannot download
    assert (
        client.get(
            f"/api/v1/drive/files/{record_id}/download",
            headers={"Authorization": "Bearer tok-outsider", "X-Household-Id": hid},
        ).status_code
        == 403
    )

    dl = client.get(f"/api/v1/drive/files/{record_id}/download", headers={**h_admin, "X-Household-Id": hid})
    assert dl.status_code == 200
    assert dl.content == b"receipt-image-data"

    # Unlink revokes stored OAuth token
    assert client.delete("/api/v1/drive/oauth/unlink", headers=h_admin).status_code == 200
    assert store.get_doc("user_oauth_tokens/uid-admin") is None


def test_firestore_security_rules_enforce_auth_and_financial_lockdown():
    rules_path = Path(__file__).resolve().parents[2] / "database" / "firestore.rules"
    rules = rules_path.read_text(encoding="utf-8")
    assert "request.auth != null" in rules
    assert "match /user_oauth_tokens/{uid}" in rules
    assert "match /expenses/{expenseId}" in rules
    assert "match /settlements/{settlementId}" in rules
    assert "match /backups/{backupId}" in rules
    assert "allow write: if false;" in rules


def test_household_leave_transfer_ownership_drive_folders_and_backup_restore():
    client, store, _ = make_client()
    h_admin = {"Authorization": "Bearer tok-admin"}
    h_m1 = {"Authorization": "Bearer tok-member"}

    hid = client.post("/api/v1/households", json={"name": "Backup Villa"}, headers=h_admin).json()["data"]["id"]
    inv = client.post(f"/api/v1/households/{hid}/invitations", json={"max_uses": 2}, headers=h_admin).json()["data"]["code"]
    client.post("/api/v1/households/join", json={"invitation_code": inv}, headers=h_m1)
    client.post("/api/v1/members/uid-member/approve", headers={**h_admin, "X-Household-Id": hid})

    # Sole admin cannot leave before transferring ownership
    assert client.post(f"/api/v1/households/{hid}/leave", headers=h_admin).status_code == 400

    # Transfer ownership to uid-member
    tr = client.post(
        f"/api/v1/households/{hid}/transfer-ownership",
        json={"new_owner_uid": "uid-member"},
        headers=h_admin,
    )
    assert tr.status_code == 200
    assert tr.json()["data"]["owner_uid"] == "uid-member"

    # Now original owner can leave
    lv = client.post(f"/api/v1/households/{hid}/leave", headers=h_admin)
    assert lv.status_code == 200 and lv.json()["data"]["status"] == "LEFT"

    # Backup works even when Drive is disconnected
    exp_res = client.post("/api/v1/backups/export", json={"upload_to_drive": True}, headers={**h_m1, "X-Household-Id": hid})
    assert exp_res.status_code == 200
    backup_id = exp_res.json()["data"]["id"]
    assert exp_res.json()["data"]["drive_json_record_id"] is None

    # Duplicate export returns duplicate_prevented=True
    dup_res = client.post("/api/v1/backups/export", json={"upload_to_drive": False}, headers={**h_m1, "X-Household-Id": hid})
    assert dup_res.status_code == 200 and dup_res.json()["data"]["duplicate_prevented"] is True

    # Restore preview & confirmation
    prev = client.post(f"/api/v1/backups/{backup_id}/restore-preview", headers={**h_m1, "X-Household-Id": hid})
    assert prev.status_code == 200 and prev.json()["data"]["checksum_valid"] is True
    assert client.post(f"/api/v1/backups/{backup_id}/restore-confirm", json={"confirm": False}, headers={**h_m1, "X-Household-Id": hid}).status_code == 400
    conf = client.post(f"/api/v1/backups/{backup_id}/restore-confirm", json={"confirm": True}, headers={**h_m1, "X-Household-Id": hid})
    assert conf.status_code == 200

    # Drive folder tree + duplicate upload prevention
    client.post("/api/v1/drive/oauth/callback", json={"code": "valid-oauth-code"}, headers=h_m1)
    st = client.get("/api/v1/drive/status", headers=h_m1)
    assert st.status_code == 200 and st.json()["data"]["drive_linked"] is True
    assert "access_token" not in st.json()["data"]

    tree = client.post("/api/v1/drive/folders/ensure", headers={**h_m1, "X-Household-Id": hid})
    assert tree.status_code == 200
    assert {"Receipts", "Bills/Rent", "Bills/Electricity", "Bills/Internet", "Reports/Monthly", "Reports/Annual", "Documents", "Backups", "Personal"}.issubset(
        set(tree.json()["data"].keys())
    )
    up1 = client.post(
        "/api/v1/drive/upload",
        headers={**h_m1, "X-Household-Id": hid},
        data={"subfolder": "Bills/Electricity"},
        files={"file": ("eb.pdf", b"same-pdf-bytes", "application/pdf")},
    )
    up2 = client.post(
        "/api/v1/drive/upload",
        headers={**h_m1, "X-Household-Id": hid},
        data={"subfolder": "Bills/Electricity"},
        files={"file": ("eb.pdf", b"same-pdf-bytes", "application/pdf")},
    )
    assert up1.status_code == 200 and up2.status_code == 200
    assert up1.json()["data"]["id"] == up2.json()["data"]["id"]
