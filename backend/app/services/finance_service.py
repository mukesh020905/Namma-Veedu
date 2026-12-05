from __future__ import annotations

import uuid
from typing import Any

from app.core.errors import bad_request, conflict, forbidden, not_found
from app.core.firebase import DocumentStore, TransactionContext, utc_now
from app.core.security import AuthenticatedUser
from app.schemas.phase3 import (
    ExpenseCreateRequest,
    ExpenseUpdateRequest,
    RecurringBillCreateRequest,
    RecurringBillGenerateRequest,
    SettlementCreateRequest,
    SettlementDisputeRequest,
)
from app.services.finance_math import (
    compute_custom_splits,
    compute_equal_splits,
    compute_meal_attendance_splits,
    compute_percentage_splits,
    compute_share_splits,
    simplify_debts,
)
from app.services.household_service import HouseholdService


class FinanceService:
    def __init__(self, store: DocumentStore, house_svc: HouseholdService) -> None:
        self._store = store
        self._house = house_svc

    def _compute_splits(
        self,
        household: dict[str, Any],
        body: ExpenseCreateRequest,
        household_id: str,
    ) -> dict[str, int]:
        members = household.get("member_uids", [])
        if body.paid_by_uid not in members:
            raise bad_request("INVALID_PAYER", "Payer must be an active household member.")

        if body.split_mode == "EQUAL":
            targets = body.participant_uids or members
            return compute_equal_splits(body.amount_paise, targets)
        if body.split_mode == "CUSTOM":
            return compute_custom_splits(body.amount_paise, body.custom_splits_paise or {})
        if body.split_mode == "PERCENTAGE":
            return compute_percentage_splits(body.amount_paise, body.percentage_basis_points or {})
        if body.split_mode == "SHARES":
            return compute_share_splits(body.amount_paise, body.shares or {})
        if body.split_mode == "MEAL_ATTENDANCE":
            if not body.meal_id:
                raise bad_request("MEAL_ID_REQUIRED", "meal_id is required for MEAL_ATTENDANCE split.")
            att_docs = self._store.query_collection(
                f"households/{household_id}/meal_attendance",
                filters=[("meal_id", "==", body.meal_id)],
                limit=50,
            )
            attending = [d["uid"] for d in att_docs if d.get("is_attending")]
            if not attending and body.participant_uids:
                attending = body.participant_uids
            return compute_meal_attendance_splits(body.amount_paise, members, attending)
        raise bad_request("UNSUPPORTED_SPLIT_MODE", f"Unsupported split mode: {body.split_mode}")

    def create_expense(
        self,
        household_id: str,
        user: AuthenticatedUser,
        body: ExpenseCreateRequest,
        idempotency_key: str | None = None,
    ) -> dict[str, Any]:
        household = self._house.require_active_member(household_id, user.uid)
        if idempotency_key:
            cached = self._store.get_doc(f"idempotency_keys/{household_id}_{idempotency_key}")
            if cached:
                return cached["response_payload"]

        splits = self._compute_splits(household, body, household_id)
        expense_id = str(uuid.uuid4())
        now = utc_now().isoformat()

        def _tx(tx: TransactionContext) -> dict[str, Any]:
            expense_doc = {
                "id": expense_id,
                "household_id": household_id,
                "title": body.title,
                "category": body.category,
                "paid_by_uid": body.paid_by_uid,
                "amount_paise": body.amount_paise,
                "split_mode": body.split_mode,
                "meal_id": body.meal_id,
                "notes": body.notes,
                "status": "ACTIVE",
                "splits": splits,
                "idempotency_key": idempotency_key,
                "version": 1,
                "created_by_uid": user.uid,
                "created_at": now,
                "updated_at": now,
            }
            tx.set_doc(f"households/{household_id}/expenses/{expense_id}", expense_doc)
            for uid, amt in splits.items():
                split_id = f"{expense_id}_{uid}"
                tx.set_doc(
                    f"households/{household_id}/expense_splits/{split_id}",
                    {
                        "id": split_id,
                        "expense_id": expense_id,
                        "uid": uid,
                        "amount_paise": amt,
                        "created_at": now,
                    },
                )
            tx.set_doc(
                f"households/{household_id}/audit_logs/{uuid.uuid4()}",
                {
                    "actor_uid": user.uid,
                    "actor_type": "USER",
                    "action": "EXPENSE_CREATED",
                    "entity_type": "expense",
                    "entity_id": expense_id,
                    "summary": f"{body.title} ({body.amount_paise} paise)",
                    "created_at": now,
                },
            )
            if idempotency_key:
                tx.set_doc(
                    f"idempotency_keys/{household_id}_{idempotency_key}",
                    {
                        "key": idempotency_key,
                        "household_id": household_id,
                        "response_payload": expense_doc,
                        "created_at": now,
                    },
                )
            return expense_doc

        return self._store.run_transaction(_tx)

    def list_expenses(self, household_id: str, uid: str, category: str | None = None) -> list[dict[str, Any]]:
        self._house.require_active_member(household_id, uid)
        filters = [("category", "==", category)] if category else None
        return self._store.query_collection(f"households/{household_id}/expenses", filters=filters, limit=100)

    def update_expense(
        self,
        household_id: str,
        expense_id: str,
        uid: str,
        body: ExpenseUpdateRequest,
    ) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        now = utc_now().isoformat()

        def _tx(tx: TransactionContext) -> dict[str, Any]:
            exp = tx.get_doc(f"households/{household_id}/expenses/{expense_id}")
            if not exp:
                raise not_found("EXPENSE_NOT_FOUND", "Expense not found.")
            if exp.get("status") == "REVERSED":
                raise bad_request("EXPENSE_REVERSED", "Cannot edit a reversed expense.")
            updates: dict[str, Any] = {"updated_at": now, "version": exp.get("version", 1) + 1}
            if body.title is not None:
                updates["title"] = body.title
            if body.category is not None:
                updates["category"] = body.category
            if body.notes is not None:
                updates["notes"] = body.notes
            updated = {**exp, **updates}
            tx.set_doc(f"households/{household_id}/expenses/{expense_id}", updated)
            tx.set_doc(
                f"households/{household_id}/audit_logs/{uuid.uuid4()}",
                {
                    "actor_uid": uid,
                    "actor_type": "USER",
                    "action": "EXPENSE_UPDATED",
                    "entity_type": "expense",
                    "entity_id": expense_id,
                    "summary": f"Updated {updated['title']}",
                    "created_at": now,
                },
            )
            return updated

        return self._store.run_transaction(_tx)

    def reverse_expense(self, household_id: str, expense_id: str, uid: str) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        now = utc_now().isoformat()

        def _tx(tx: TransactionContext) -> dict[str, Any]:
            exp = tx.get_doc(f"households/{household_id}/expenses/{expense_id}")
            if not exp:
                raise not_found("EXPENSE_NOT_FOUND", "Expense not found.")
            if exp.get("status") == "REVERSED":
                raise conflict("ALREADY_REVERSED", "Expense is already reversed.")
            updated = {**exp, "status": "REVERSED", "updated_at": now, "version": exp.get("version", 1) + 1}
            tx.set_doc(f"households/{household_id}/expenses/{expense_id}", updated)
            tx.set_doc(
                f"households/{household_id}/audit_logs/{uuid.uuid4()}",
                {
                    "actor_uid": uid,
                    "actor_type": "USER",
                    "action": "EXPENSE_REVERSED",
                    "entity_type": "expense",
                    "entity_id": expense_id,
                    "summary": f"Reversed {exp['title']} ({exp['amount_paise']} paise)",
                    "created_at": now,
                },
            )
            return updated

        return self._store.run_transaction(_tx)

    def compute_member_balances(self, household_id: str, uid: str) -> dict[str, Any]:
        household = self._house.require_active_member(household_id, uid)
        balances: dict[str, int] = {m: 0 for m in household.get("member_uids", [])}

        expenses = self._store.query_collection(f"households/{household_id}/expenses", limit=500)
        for exp in expenses:
            if exp.get("status") != "ACTIVE":
                continue
            payer = exp["paid_by_uid"]
            balances[payer] = balances.get(payer, 0) + exp["amount_paise"]
            for participant, share in exp.get("splits", {}).items():
                balances[participant] = balances.get(participant, 0) - share

        settlements = self._store.query_collection(f"households/{household_id}/settlements", limit=500)
        for st in settlements:
            if st.get("status") != "CONFIRMED":
                continue
            balances[st["payer_uid"]] = balances.get(st["payer_uid"], 0) + st["amount_paise"]
            balances[st["receiver_uid"]] = balances.get(st["receiver_uid"], 0) - st["amount_paise"]

        return {
            "balances_paise": balances,
            "simplified_transfers": simplify_debts(balances),
        }

    def create_settlement(
        self,
        household_id: str,
        user: AuthenticatedUser,
        body: SettlementCreateRequest,
        idempotency_key: str | None = None,
    ) -> dict[str, Any]:
        household = self._house.require_active_member(household_id, user.uid)
        if body.receiver_uid not in household.get("member_uids", []):
            raise bad_request("INVALID_RECEIVER", "Receiver must be an active household member.")
        if body.receiver_uid == user.uid:
            raise bad_request("SELF_SETTLEMENT", "Cannot settle with yourself.")
        if idempotency_key:
            cached = self._store.get_doc(f"idempotency_keys/{household_id}_{idempotency_key}")
            if cached:
                return cached["response_payload"]

        settlement_id = str(uuid.uuid4())
        now = utc_now().isoformat()
        doc = {
            "id": settlement_id,
            "household_id": household_id,
            "payer_uid": user.uid,
            "receiver_uid": body.receiver_uid,
            "amount_paise": body.amount_paise,
            "payment_method": body.payment_method,
            "upi_reference": body.upi_reference,
            "notes": body.notes,
            "status": "PENDING_CONFIRMATION",
            "idempotency_key": idempotency_key,
            "confirmed_at": None,
            "created_at": now,
            "updated_at": now,
        }

        def _tx(tx: TransactionContext) -> dict[str, Any]:
            tx.set_doc(f"households/{household_id}/settlements/{settlement_id}", doc)
            if idempotency_key:
                tx.set_doc(
                    f"idempotency_keys/{household_id}_{idempotency_key}",
                    {
                        "key": idempotency_key,
                        "household_id": household_id,
                        "response_payload": doc,
                        "created_at": now,
                    },
                )
            return doc

        return self._store.run_transaction(_tx)

    def confirm_settlement(self, household_id: str, settlement_id: str, uid: str) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        now = utc_now().isoformat()

        def _tx(tx: TransactionContext) -> dict[str, Any]:
            st = tx.get_doc(f"households/{household_id}/settlements/{settlement_id}")
            if not st:
                raise not_found("SETTLEMENT_NOT_FOUND", "Settlement not found.")
            if st["receiver_uid"] != uid:
                raise forbidden("RECIPIENT_ONLY", "Only the recipient can confirm payment receipt.")
            if st["status"] != "PENDING_CONFIRMATION":
                raise conflict("INVALID_SETTLEMENT_STATE", f"Settlement is already {st['status']}.")
            updated = {**st, "status": "CONFIRMED", "confirmed_at": now, "updated_at": now}
            tx.set_doc(f"households/{household_id}/settlements/{settlement_id}", updated)
            tx.set_doc(
                f"households/{household_id}/audit_logs/{uuid.uuid4()}",
                {
                    "actor_uid": uid,
                    "actor_type": "USER",
                    "action": "SETTLEMENT_CONFIRMED",
                    "entity_type": "settlement",
                    "entity_id": settlement_id,
                    "summary": f"Confirmed {st['amount_paise']} paise from {st['payer_uid']}",
                    "created_at": now,
                },
            )
            return updated

        return self._store.run_transaction(_tx)

    def dispute_settlement(
        self,
        household_id: str,
        settlement_id: str,
        uid: str,
        body: SettlementDisputeRequest,
    ) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        now = utc_now().isoformat()

        def _tx(tx: TransactionContext) -> dict[str, Any]:
            st = tx.get_doc(f"households/{household_id}/settlements/{settlement_id}")
            if not st:
                raise not_found("SETTLEMENT_NOT_FOUND", "Settlement not found.")
            if st["receiver_uid"] != uid:
                raise forbidden("RECIPIENT_ONLY", "Only the recipient can dispute a settlement.")
            updated = {**st, "status": "DISPUTED", "dispute_reason": body.reason, "updated_at": now}
            tx.set_doc(f"households/{household_id}/settlements/{settlement_id}", updated)
            return updated

        return self._store.run_transaction(_tx)

    def create_recurring_bill(
        self,
        household_id: str,
        uid: str,
        body: RecurringBillCreateRequest,
    ) -> dict[str, Any]:
        self._house.require_admin(household_id, uid)
        bill_id = str(uuid.uuid4())
        now = utc_now().isoformat()
        bill = {
            "id": bill_id,
            "household_id": household_id,
            "title": body.title,
            "category": body.category,
            "amount_paise": body.amount_paise,
            "split_mode": body.split_mode,
            "custom_splits_paise": body.custom_splits_paise,
            "day_of_month": body.day_of_month,
            "last_generated_period": None,
            "is_active": True,
            "created_by_uid": uid,
            "created_at": now,
        }
        self._store.set_doc(f"households/{household_id}/recurring_bills/{bill_id}", bill)
        return bill

    def generate_recurring_bill_expense(
        self,
        household_id: str,
        bill_id: str,
        user: AuthenticatedUser,
        body: RecurringBillGenerateRequest,
    ) -> dict[str, Any]:
        self._house.require_active_member(household_id, user.uid)
        bill = self._store.get_doc(f"households/{household_id}/recurring_bills/{bill_id}")
        if not bill:
            raise not_found("BILL_NOT_FOUND", "Recurring bill not found.")
        if bill.get("last_generated_period") == body.period:
            raise conflict("DUPLICATE_BILL_PERIOD", f"Bill already generated for period {body.period}.")

        expense = self.create_expense(
            household_id=household_id,
            user=user,
            body=ExpenseCreateRequest(
                title=f"{bill['title']} ({body.period})",
                category=bill["category"],
                paid_by_uid=body.paid_by_uid,
                amount_paise=bill["amount_paise"],
                split_mode=bill["split_mode"],
                custom_splits_paise=bill.get("custom_splits_paise"),
            ),
            idempotency_key=f"bill_{bill_id}_{body.period}",
        )
        self._store.set_doc(
            f"households/{household_id}/recurring_bills/{bill_id}",
            {"last_generated_period": body.period},
            merge=True,
        )
        return expense
