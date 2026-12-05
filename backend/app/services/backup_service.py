from __future__ import annotations

import csv
import hashlib
import io
import json
import uuid
from typing import Any

from app.core.errors import bad_request, not_found
from app.core.firebase import DocumentStore, utc_now
from app.integrations.google_drive import GoogleDriveService
from app.services.household_service import HouseholdService

SENSITIVE_KEYS = {"access_token", "refresh_token", "password", "api_key", "gemini_api_key", "private_key"}


def _sanitize_record(rec: dict[str, Any]) -> dict[str, Any]:
    return {k: v for k, v in rec.items() if k.lower() not in SENSITIVE_KEYS}


class BackupService:
    def __init__(
        self,
        store: DocumentStore,
        house_svc: HouseholdService,
        drive_svc: GoogleDriveService,
    ) -> None:
        self._store = store
        self._house = house_svc
        self._drive = drive_svc

    def export_backup(
        self,
        household_id: str,
        uid: str,
        upload_to_drive: bool = True,
    ) -> dict[str, Any]:
        household = self._house.require_admin(household_id, uid)
        members = [_sanitize_record(d) for d in self._store.query_collection(f"households/{household_id}/household_members")]
        expenses = [_sanitize_record(d) for d in self._store.query_collection(f"households/{household_id}/expenses")]
        splits = [_sanitize_record(d) for d in self._store.query_collection(f"households/{household_id}/expense_splits")]
        settlements = [_sanitize_record(d) for d in self._store.query_collection(f"households/{household_id}/settlements")]
        bills = [_sanitize_record(d) for d in self._store.query_collection(f"households/{household_id}/recurring_bills")]
        groceries = [_sanitize_record(d) for d in self._store.query_collection(f"households/{household_id}/groceries")]
        tasks = [_sanitize_record(d) for d in self._store.query_collection(f"households/{household_id}/tasks")]

        now = utc_now().isoformat()
        data_snapshot = {
            "household_id": household_id,
            "household": _sanitize_record(household),
            "members": members,
            "expenses": expenses,
            "expense_splits": splits,
            "settlements": settlements,
            "recurring_bills": bills,
            "groceries": groceries,
            "tasks": tasks,
        }
        checksum = hashlib.sha256(json.dumps(data_snapshot, sort_keys=True).encode("utf-8")).hexdigest()
        payload = {
            "export_type": "NAMBA_VEEDU_APP_BACKUP_V1",
            "exported_by_uid": uid,
            "exported_at": now,
            **data_snapshot,
        }
        json_bytes = json.dumps(payload, sort_keys=True, indent=2).encode("utf-8")

        existing_backups = self.list_backups(household_id, uid)
        if existing_backups and existing_backups[0].get("checksum_sha256") == checksum:
            return {**existing_backups[0], "duplicate_prevented": True}

        csv_buf = io.StringIO()
        writer = csv.writer(csv_buf)
        writer.writerow(["expense_id", "title", "category", "amount_paise", "paid_by_uid", "status", "created_at"])
        for exp in expenses:
            writer.writerow([
                exp.get("id", ""),
                exp.get("title", ""),
                exp.get("category", ""),
                exp.get("amount_paise", 0),
                exp.get("paid_by_uid", ""),
                exp.get("status", "ACTIVE"),
                exp.get("created_at", ""),
            ])
        csv_bytes = csv_buf.getvalue().encode("utf-8")

        drive_json_record_id: str | None = None
        drive_csv_record_id: str | None = None
        drive_status = self._drive.get_drive_status(uid)
        if upload_to_drive and drive_status["drive_linked"]:
            ts_tag = utc_now().strftime("%Y%m%d_%H%M%S")
            j_meta = self._drive.upload_household_file(
                uid, household_id, "Backups", f"backup_{household_id}_{ts_tag}.json", "application/json", json_bytes
            )
            c_meta = self._drive.upload_household_file(
                uid, household_id, "Backups", f"expenses_{household_id}_{ts_tag}.csv", "text/csv", csv_bytes
            )
            drive_json_record_id = j_meta["id"]
            drive_csv_record_id = c_meta["id"]

        backup_id = str(uuid.uuid4())
        meta = {
            "id": backup_id,
            "household_id": household_id,
            "created_by_uid": uid,
            "status": "COMPLETED",
            "checksum_sha256": checksum,
            "record_counts": {
                "members": len(members),
                "expenses": len(expenses),
                "settlements": len(settlements),
                "groceries": len(groceries),
                "tasks": len(tasks),
            },
            "drive_json_record_id": drive_json_record_id,
            "drive_csv_record_id": drive_csv_record_id,
            "payload": payload,
            "created_at": now,
        }
        self._store.set_doc(f"households/{household_id}/backups/{backup_id}", meta)
        self._store.set_doc(
            f"households/{household_id}/audit_logs/{uuid.uuid4()}",
            {
                "actor_uid": uid,
                "actor_type": "ADMIN",
                "action": "BACKUP_EXPORTED",
                "entity_type": "backup",
                "entity_id": backup_id,
                "summary": f"Exported application backup ({len(expenses)} expenses)",
                "created_at": now,
            },
        )
        return {k: v for k, v in meta.items() if k != "payload"}

    def list_backups(self, household_id: str, uid: str) -> list[dict[str, Any]]:
        self._house.require_admin(household_id, uid)
        docs = self._store.query_collection(f"households/{household_id}/backups")
        cleaned = [{k: v for k, v in d.items() if k != "payload"} for d in docs]
        return sorted(cleaned, key=lambda d: d.get("created_at", ""), reverse=True)

    def restore_preview(self, household_id: str, uid: str, backup_id: str) -> dict[str, Any]:
        self._house.require_admin(household_id, uid)
        doc = self._store.get_doc(f"households/{household_id}/backups/{backup_id}")
        if not doc or "payload" not in doc:
            raise not_found("BACKUP_NOT_FOUND", "Backup record not found.")
        payload = doc["payload"]
        data_snapshot = {
            "household_id": payload.get("household_id"),
            "household": payload.get("household"),
            "members": payload.get("members", []),
            "expenses": payload.get("expenses", []),
            "expense_splits": payload.get("expense_splits", []),
            "settlements": payload.get("settlements", []),
            "recurring_bills": payload.get("recurring_bills", []),
            "groceries": payload.get("groceries", []),
            "tasks": payload.get("tasks", []),
        }
        actual_sha = hashlib.sha256(json.dumps(data_snapshot, sort_keys=True).encode("utf-8")).hexdigest()
        valid_checksum = actual_sha == doc.get("checksum_sha256")
        if not valid_checksum:
            raise bad_request("BACKUP_CORRUPTED", "Backup checksum validation failed.")

        existing_exp_ids = {e["id"] for e in self._store.query_collection(f"households/{household_id}/expenses")}
        existing_groc_ids = {g["id"] for g in self._store.query_collection(f"households/{household_id}/groceries")}
        backup_exps = payload.get("expenses", [])
        backup_grocs = payload.get("groceries", [])

        return {
            "backup_id": backup_id,
            "checksum_valid": valid_checksum,
            "requires_confirmation": True,
            "expenses_to_restore": sum(1 for e in backup_exps if e.get("id") not in existing_exp_ids),
            "expenses_duplicates_skipped": sum(1 for e in backup_exps if e.get("id") in existing_exp_ids),
            "groceries_to_restore": sum(1 for g in backup_grocs if g.get("id") not in existing_groc_ids),
            "groceries_duplicates_skipped": sum(1 for g in backup_grocs if g.get("id") in existing_groc_ids),
        }

    def restore_confirm(self, household_id: str, uid: str, backup_id: str, confirm: bool) -> dict[str, Any]:
        if not confirm:
            raise bad_request("CONFIRMATION_REQUIRED", "Explicit confirmation is required before restoring backup data.")
        preview = self.restore_preview(household_id, uid, backup_id)
        doc = self._store.get_doc(f"households/{household_id}/backups/{backup_id}") or {}
        payload = doc.get("payload", {})
        existing_exp_ids = {e["id"] for e in self._store.query_collection(f"households/{household_id}/expenses")}
        existing_groc_ids = {g["id"] for g in self._store.query_collection(f"households/{household_id}/groceries")}

        restored_exps = 0
        for exp in payload.get("expenses", []):
            eid = exp.get("id")
            if eid and eid not in existing_exp_ids:
                self._store.set_doc(f"households/{household_id}/expenses/{eid}", _sanitize_record(exp))
                restored_exps += 1

        restored_grocs = 0
        for g in payload.get("groceries", []):
            gid = g.get("id")
            if gid and gid not in existing_groc_ids:
                self._store.set_doc(f"households/{household_id}/groceries/{gid}", _sanitize_record(g))
                restored_grocs += 1

        now = utc_now().isoformat()
        self._store.set_doc(
            f"households/{household_id}/audit_logs/{uuid.uuid4()}",
            {
                "actor_uid": uid,
                "actor_type": "ADMIN",
                "action": "BACKUP_RESTORED",
                "entity_type": "backup",
                "entity_id": backup_id,
                "summary": f"Restored {restored_exps} expenses and {restored_grocs} groceries (duplicates skipped)",
                "created_at": now,
            },
        )
        return {
            "backup_id": backup_id,
            "restored_expenses": restored_exps,
            "restored_groceries": restored_grocs,
            "skipped_duplicates": preview["expenses_duplicates_skipped"] + preview["groceries_duplicates_skipped"],
        }
