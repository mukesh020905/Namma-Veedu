from __future__ import annotations

from datetime import timedelta
import secrets
import uuid
from typing import Any

from app.core.errors import bad_request, conflict, forbidden, not_found
from app.core.firebase import DocumentStore, TransactionContext, utc_now
from app.core.security import AuthenticatedUser
from app.schemas.phase2 import (
    HouseholdCreateRequest,
    HouseholdSettingsUpdate,
    HouseholdUpdateRequest,
    InvitationCreateRequest,
    UserProfileUpdate,
)


class HouseholdService:
    def __init__(self, store: DocumentStore) -> None:
        self._store = store

    def sync_user_session(self, user: AuthenticatedUser) -> dict[str, Any]:
        now = utc_now().isoformat()
        existing = self._store.get_doc(f"users/{user.uid}")
        if existing is None:
            profile = {
                "uid": user.uid,
                "email": user.email,
                "display_name": user.display_name,
                "phone": None,
                "preferred_language": "tanglish",
                "active_household_id": None,
                "household_ids": [],
                "drive_linked": False,
                "drive_root_folder_id": None,
                "created_at": now,
                "updated_at": now,
            }
            self._store.set_doc(f"users/{user.uid}", profile)
            return profile

        updated = {
            **existing,
            "email": user.email or existing.get("email", ""),
            "display_name": existing.get("display_name") or user.display_name,
            "updated_at": now,
        }
        self._store.set_doc(f"users/{user.uid}", updated, merge=True)
        return updated

    def get_user_profile(self, uid: str) -> dict[str, Any]:
        profile = self._store.get_doc(f"users/{uid}")
        if not profile:
            raise not_found("USER_NOT_FOUND", "User profile not found.")
        return profile

    def update_user_profile(self, uid: str, body: UserProfileUpdate) -> dict[str, Any]:
        profile = self.get_user_profile(uid)
        updates: dict[str, Any] = {"updated_at": utc_now().isoformat()}
        if body.display_name is not None:
            updates["display_name"] = body.display_name
        if body.phone is not None:
            updates["phone"] = body.phone
        if body.preferred_language is not None:
            updates["preferred_language"] = body.preferred_language
        if body.active_household_id is not None:
            if body.active_household_id not in profile.get("household_ids", []):
                raise forbidden("HOUSEHOLD_ACCESS_DENIED", "Cannot switch to a household you are not a member of.")
            updates["active_household_id"] = body.active_household_id
        self._store.set_doc(f"users/{uid}", updates, merge=True)
        return {**profile, **updates}

    def create_household(
        self,
        user: AuthenticatedUser,
        body: HouseholdCreateRequest,
        idempotency_key: str | None = None,
    ) -> dict[str, Any]:
        if idempotency_key:
            cached = self._store.get_doc(f"idempotency_keys/{user.uid}_{idempotency_key}")
            if cached:
                return cached["response_payload"]

        self.sync_user_session(user)
        household_id = str(uuid.uuid4())
        now = utc_now().isoformat()

        def _tx(tx: TransactionContext) -> dict[str, Any]:
            user_doc = tx.get_doc(f"users/{user.uid}") or {}
            household_doc = {
                "id": household_id,
                "name": body.name,
                "address": body.address,
                "currency": "INR",
                "created_by_uid": user.uid,
                "member_uids": [user.uid],
                "admin_uids": [user.uid],
                "settings": {
                    "house_rules": "Respect quiet hours and mark dinner before 7:00 PM.",
                    "playful_copy_enabled": True,
                    "breakfast_cutoff": "07:30",
                    "lunch_cutoff": "11:00",
                    "dinner_cutoff": "19:00",
                },
                "is_active": True,
                "created_at": now,
                "updated_at": now,
            }
            member_doc = {
                "uid": user.uid,
                "display_name": user_doc.get("display_name", user.display_name),
                "email": user.email,
                "role": "ADMIN",
                "status": "ACTIVE",
                "joined_at": now,
                "updated_at": now,
            }
            existing_ids = list(user_doc.get("household_ids", []))
            if household_id not in existing_ids:
                existing_ids.append(household_id)
            tx.set_doc(f"households/{household_id}", household_doc)
            tx.set_doc(f"households/{household_id}/household_members/{user.uid}", member_doc)
            tx.set_doc(
                f"users/{user.uid}",
                {
                    "household_ids": existing_ids,
                    "active_household_id": household_id,
                    "updated_at": now,
                },
                merge=True,
            )
            if idempotency_key:
                tx.set_doc(
                    f"idempotency_keys/{user.uid}_{idempotency_key}",
                    {
                        "key": idempotency_key,
                        "uid": user.uid,
                        "household_id": household_id,
                        "response_payload": household_doc,
                        "created_at": now,
                    },
                )
            return household_doc

        return self._store.run_transaction(_tx)

    def list_user_households(self, uid: str) -> list[dict[str, Any]]:
        return self._store.query_collection(
            "households",
            filters=[("member_uids", "array_contains", uid)],
            limit=25,
        )

    def require_active_member(self, household_id: str, uid: str) -> dict[str, Any]:
        household = self._store.get_doc(f"households/{household_id}")
        if not household:
            raise not_found("HOUSEHOLD_NOT_FOUND", "Household not found.")
        member = self._store.get_doc(f"households/{household_id}/household_members/{uid}")
        if not member or member.get("status") != "ACTIVE" or uid not in household.get("member_uids", []):
            raise forbidden("HOUSEHOLD_ACCESS_DENIED", "You are not an active member of this household.")
        return household

    def require_admin(self, household_id: str, uid: str) -> dict[str, Any]:
        household = self.require_active_member(household_id, uid)
        member = self._store.get_doc(f"households/{household_id}/household_members/{uid}")
        if not member or member.get("role") != "ADMIN" or uid not in household.get("admin_uids", []):
            raise forbidden("ADMIN_REQUIRED", "Only household admins can perform this action.")
        return household

    def get_household(self, household_id: str, uid: str) -> dict[str, Any]:
        return self.require_active_member(household_id, uid)

    def update_household(self, household_id: str, uid: str, body: HouseholdUpdateRequest) -> dict[str, Any]:
        household = self.require_admin(household_id, uid)
        updates: dict[str, Any] = {"updated_at": utc_now().isoformat()}
        if body.name is not None:
            updates["name"] = body.name
        if body.address is not None:
            updates["address"] = body.address
        self._store.set_doc(f"households/{household_id}", updates, merge=True)
        return {**household, **updates}

    def update_settings(self, household_id: str, uid: str, body: HouseholdSettingsUpdate) -> dict[str, Any]:
        household = self.require_admin(household_id, uid)
        settings = dict(household.get("settings", {}))
        for field in ("house_rules", "playful_copy_enabled", "breakfast_cutoff", "lunch_cutoff", "dinner_cutoff"):
            val = getattr(body, field)
            if val is not None:
                settings[field] = val
        updates = {"settings": settings, "updated_at": utc_now().isoformat()}
        self._store.set_doc(f"households/{household_id}", updates, merge=True)
        return {**household, **updates}

    def create_invitation(self, household_id: str, uid: str, body: InvitationCreateRequest) -> dict[str, Any]:
        self.require_admin(household_id, uid)
        code = secrets.token_hex(4).upper()
        now = utc_now()
        invitation = {
            "code": code,
            "household_id": household_id,
            "invited_by_uid": uid,
            "max_uses": body.max_uses,
            "uses_count": 0,
            "expires_at": (now + timedelta(hours=body.expires_in_hours)).isoformat(),
            "is_active": True,
            "created_at": now.isoformat(),
        }
        self._store.set_doc(f"household_invitations/{code}", invitation)
        return invitation

    def join_household(self, user: AuthenticatedUser, code: str) -> dict[str, Any]:
        self.sync_user_session(user)
        norm_code = code.strip().upper()
        now = utc_now()

        def _tx(tx: TransactionContext) -> dict[str, Any]:
            inv = tx.get_doc(f"household_invitations/{norm_code}")
            if not inv or not inv.get("is_active", False):
                raise not_found("INVITATION_INVALID", "Invitation code is invalid or inactive.")
            if inv.get("uses_count", 0) >= inv.get("max_uses", 1):
                raise bad_request("INVITATION_EXHAUSTED", "Invitation code has reached its usage limit.")
            if inv["expires_at"] < now.isoformat():
                raise bad_request("INVITATION_EXPIRED", "Invitation code has expired.")

            hid = inv["household_id"]
            existing_member = tx.get_doc(f"households/{hid}/household_members/{user.uid}")
            if existing_member and existing_member.get("status") in ("ACTIVE", "PENDING"):
                raise conflict("ALREADY_MEMBER_OR_PENDING", "You already belong to or have a pending request for this household.")

            user_doc = tx.get_doc(f"users/{user.uid}") or {}
            member_doc = {
                "uid": user.uid,
                "display_name": user_doc.get("display_name", user.display_name),
                "email": user.email,
                "role": "MEMBER",
                "status": "PENDING",
                "joined_at": None,
                "updated_at": now.isoformat(),
            }
            tx.set_doc(f"households/{hid}/household_members/{user.uid}", member_doc)
            tx.set_doc(
                f"household_invitations/{norm_code}",
                {"uses_count": inv.get("uses_count", 0) + 1},
                merge=True,
            )
            return member_doc

        return self._store.run_transaction(_tx)

    def list_members(self, household_id: str, uid: str) -> list[dict[str, Any]]:
        self.require_active_member(household_id, uid)
        return self._store.query_collection(f"households/{household_id}/household_members", limit=50)

    def approve_member(self, household_id: str, admin_uid: str, target_uid: str) -> dict[str, Any]:
        self.require_admin(household_id, admin_uid)
        now = utc_now().isoformat()

        def _tx(tx: TransactionContext) -> dict[str, Any]:
            member = tx.get_doc(f"households/{household_id}/household_members/{target_uid}")
            if not member:
                raise not_found("MEMBER_NOT_FOUND", "Member request not found.")
            household = tx.get_doc(f"households/{household_id}") or {}
            target_user = tx.get_doc(f"users/{target_uid}") or {}
            member_uids = list(household.get("member_uids", []))
            if target_uid not in member_uids:
                member_uids.append(target_uid)

            updated_member = {**member, "status": "ACTIVE", "joined_at": now, "updated_at": now}
            tx.set_doc(f"households/{household_id}/household_members/{target_uid}", updated_member)
            tx.set_doc(f"households/{household_id}", {"member_uids": member_uids, "updated_at": now}, merge=True)

            hids = list(target_user.get("household_ids", []))
            if household_id not in hids:
                hids.append(household_id)
            tx.set_doc(
                f"users/{target_uid}",
                {
                    "household_ids": hids,
                    "active_household_id": target_user.get("active_household_id") or household_id,
                    "updated_at": now,
                },
                merge=True,
            )
            return updated_member

        return self._store.run_transaction(_tx)

    def update_member_role(self, household_id: str, admin_uid: str, target_uid: str, role: str) -> dict[str, Any]:
        self.require_admin(household_id, admin_uid)
        now = utc_now().isoformat()

        def _tx(tx: TransactionContext) -> dict[str, Any]:
            member = tx.get_doc(f"households/{household_id}/household_members/{target_uid}")
            if not member or member.get("status") != "ACTIVE":
                raise not_found("MEMBER_NOT_FOUND", "Active member not found.")
            household = tx.get_doc(f"households/{household_id}") or {}
            admin_uids = list(household.get("admin_uids", []))
            if role == "ADMIN" and target_uid not in admin_uids:
                admin_uids.append(target_uid)
            elif role == "MEMBER" and target_uid in admin_uids:
                if len(admin_uids) <= 1:
                    raise bad_request("LAST_ADMIN", "Household must have at least one admin.")
                admin_uids.remove(target_uid)

            updated = {**member, "role": role, "updated_at": now}
            tx.set_doc(f"households/{household_id}/household_members/{target_uid}", updated)
            tx.set_doc(f"households/{household_id}", {"admin_uids": admin_uids, "updated_at": now}, merge=True)
            return updated

        return self._store.run_transaction(_tx)

    def remove_member(self, household_id: str, admin_uid: str, target_uid: str) -> dict[str, Any]:
        self.require_admin(household_id, admin_uid)
        now = utc_now().isoformat()

        def _tx(tx: TransactionContext) -> dict[str, Any]:
            member = tx.get_doc(f"households/{household_id}/household_members/{target_uid}")
            if not member:
                raise not_found("MEMBER_NOT_FOUND", "Member not found.")
            household = tx.get_doc(f"households/{household_id}") or {}
            target_user = tx.get_doc(f"users/{target_uid}") or {}
            admin_uids = [u for u in household.get("admin_uids", []) if u != target_uid]
            member_uids = [u for u in household.get("member_uids", []) if u != target_uid]
            if member.get("status") == "ACTIVE" and not admin_uids:
                raise bad_request("LAST_ADMIN", "Cannot remove the last admin of a household.")

            updated = {**member, "status": "REMOVED", "updated_at": now}
            tx.set_doc(f"households/{household_id}/household_members/{target_uid}", updated)
            tx.set_doc(
                f"households/{household_id}",
                {"member_uids": member_uids, "admin_uids": admin_uids, "updated_at": now},
                merge=True,
            )
            hids = [h for h in target_user.get("household_ids", []) if h != household_id]
            active_hid = target_user.get("active_household_id")
            if active_hid == household_id:
                active_hid = hids[0] if hids else None
            tx.set_doc(
                f"users/{target_uid}",
                {"household_ids": hids, "active_household_id": active_hid, "updated_at": now},
                merge=True,
            )
            return updated

        return self._store.run_transaction(_tx)

    def leave_household(self, household_id: str, uid: str) -> dict[str, Any]:
        self.require_active_member(household_id, uid)
        now = utc_now().isoformat()

        def _tx(tx: TransactionContext) -> dict[str, Any]:
            member = tx.get_doc(f"households/{household_id}/household_members/{uid}")
            if not member:
                raise not_found("MEMBER_NOT_FOUND", "Member not found.")
            household = tx.get_doc(f"households/{household_id}") or {}
            user_doc = tx.get_doc(f"users/{uid}") or {}
            admin_uids = [u for u in household.get("admin_uids", []) if u != uid]
            member_uids = [u for u in household.get("member_uids", []) if u != uid]
            if member.get("role") == "ADMIN" and not admin_uids:
                raise bad_request("LAST_ADMIN", "Transfer ownership or promote another admin before leaving.")
            if household.get("created_by_uid") == uid and admin_uids:
                raise bad_request("OWNER_TRANSFER_REQUIRED", "Transfer household ownership before leaving.")

            updated = {**member, "status": "LEFT", "updated_at": now}
            tx.set_doc(f"households/{household_id}/household_members/{uid}", updated)
            tx.set_doc(
                f"households/{household_id}",
                {"member_uids": member_uids, "admin_uids": admin_uids, "updated_at": now},
                merge=True,
            )
            hids = [h for h in user_doc.get("household_ids", []) if h != household_id]
            active_hid = user_doc.get("active_household_id")
            if active_hid == household_id:
                active_hid = hids[0] if hids else None
            tx.set_doc(
                f"users/{uid}",
                {"household_ids": hids, "active_household_id": active_hid, "updated_at": now},
                merge=True,
            )
            return updated

        return self._store.run_transaction(_tx)

    def transfer_ownership(self, household_id: str, actor_uid: str, new_owner_uid: str) -> dict[str, Any]:
        household = self.require_admin(household_id, actor_uid)
        if household.get("created_by_uid") != actor_uid:
            raise forbidden("OWNER_ONLY", "Only the current household owner can transfer ownership.")
        if new_owner_uid == actor_uid:
            raise bad_request("SAME_OWNER", "New owner must be another active member.")
        now = utc_now().isoformat()

        def _tx(tx: TransactionContext) -> dict[str, Any]:
            target = tx.get_doc(f"households/{household_id}/household_members/{new_owner_uid}")
            if not target or target.get("status") != "ACTIVE":
                raise bad_request("INVALID_NEW_OWNER", "Target user must be an active household member.")
            hh = tx.get_doc(f"households/{household_id}") or {}
            admin_uids = list(hh.get("admin_uids", []))
            if new_owner_uid not in admin_uids:
                admin_uids.append(new_owner_uid)
            tx.set_doc(
                f"households/{household_id}",
                {"created_by_uid": new_owner_uid, "admin_uids": admin_uids, "updated_at": now},
                merge=True,
            )
            updated_target = {**target, "role": "ADMIN", "updated_at": now}
            tx.set_doc(f"households/{household_id}/household_members/{new_owner_uid}", updated_target)
            return {"household_id": household_id, "owner_uid": new_owner_uid, "admin_uids": admin_uids}

        res = self._store.run_transaction(_tx)
        self._store.set_doc(
            f"households/{household_id}/audit_logs/{uuid.uuid4()}",
            {
                "actor_uid": actor_uid,
                "actor_type": "OWNER",
                "action": "TRANSFER_OWNERSHIP",
                "entity_type": "household",
                "entity_id": household_id,
                "summary": f"Ownership transferred from {actor_uid} to {new_owner_uid}",
                "created_at": now,
            },
        )
        return res
