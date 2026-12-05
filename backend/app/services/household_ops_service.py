from __future__ import annotations

import uuid
from typing import Any

from app.core.errors import bad_request, conflict, not_found
from app.core.firebase import DocumentStore, TransactionContext, utc_now
from app.core.security import AuthenticatedUser
from app.schemas.phase3 import ExpenseCreateRequest
from app.schemas.phase4 import (
    AttendanceUpdateRequest,
    GroceryCreateRequest,
    GroceryPurchaseRequest,
    GuestCreateRequest,
    InventoryAdjustRequest,
    InventoryCreateRequest,
    MaintenanceCreateRequest,
    MaintenanceUpdateRequest,
    MealAttendanceUpdateRequest,
    TaskCreateRequest,
)
from app.services.finance_service import FinanceService
from app.services.household_service import HouseholdService


class HouseholdOpsService:
    def __init__(
        self,
        store: DocumentStore,
        house_svc: HouseholdService,
        finance_svc: FinanceService,
    ) -> None:
        self._store = store
        self._house = house_svc
        self._finance = finance_svc

    # --- Attendance / Availability (Voluntary, No GPS) ---
    def update_attendance(self, household_id: str, uid: str, body: AttendanceUpdateRequest) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        doc_id = f"{body.date}_{uid}"
        doc = {
            "id": doc_id,
            "household_id": household_id,
            "uid": uid,
            "date": body.date,
            "status": body.status,
            "expected_return_date": body.expected_return_date,
            "notes": body.notes,
            "updated_at": utc_now().isoformat(),
        }
        self._store.set_doc(f"households/{household_id}/attendance/{doc_id}", doc)
        return doc

    def list_attendance(self, household_id: str, uid: str, date: str | None = None) -> list[dict[str, Any]]:
        self._house.require_active_member(household_id, uid)
        filters = [("date", "==", date)] if date else None
        return self._store.query_collection(f"households/{household_id}/attendance", filters=filters, limit=100)

    # --- Food / Meal Attendance ---
    def update_meal_attendance(
        self,
        household_id: str,
        uid: str,
        body: MealAttendanceUpdateRequest,
    ) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        meal_id = f"{body.meal_date}_{body.meal_type}"
        doc_id = f"{meal_id}_{uid}"
        doc = {
            "id": doc_id,
            "meal_id": meal_id,
            "meal_date": body.meal_date,
            "meal_type": body.meal_type,
            "uid": uid,
            "is_attending": body.is_attending,
            "guest_count": body.guest_count,
            "updated_at": utc_now().isoformat(),
        }
        self._store.set_doc(f"households/{household_id}/meal_attendance/{doc_id}", doc)
        return doc

    def list_meal_attendance(self, household_id: str, uid: str, meal_date: str | None = None) -> list[dict[str, Any]]:
        self._house.require_active_member(household_id, uid)
        filters = [("meal_date", "==", meal_date)] if meal_date else None
        return self._store.query_collection(f"households/{household_id}/meal_attendance", filters=filters, limit=100)

    # --- Groceries ---
    def add_grocery(self, household_id: str, uid: str, body: GroceryCreateRequest) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        gid = str(uuid.uuid4())
        now = utc_now().isoformat()
        doc = {
            "id": gid,
            "household_id": household_id,
            "name": body.name,
            "category": body.category,
            "quantity": body.quantity,
            "unit": body.unit,
            "estimated_price_paise": body.estimated_price_paise,
            "actual_price_paise": None,
            "priority": body.priority,
            "status": "PENDING",
            "added_by_uid": uid,
            "purchased_by_uid": None,
            "expense_id": None,
            "updated_at": now,
        }
        self._store.set_doc(f"households/{household_id}/groceries/{gid}", doc)
        return doc

    def list_groceries(self, household_id: str, uid: str) -> list[dict[str, Any]]:
        self._house.require_active_member(household_id, uid)
        return self._store.query_collection(f"households/{household_id}/groceries", limit=100)

    def purchase_grocery(
        self,
        household_id: str,
        grocery_id: str,
        user: AuthenticatedUser,
        body: GroceryPurchaseRequest,
    ) -> dict[str, Any]:
        self._house.require_active_member(household_id, user.uid)
        item = self._store.get_doc(f"households/{household_id}/groceries/{grocery_id}")
        if not item:
            raise not_found("GROCERY_NOT_FOUND", "Grocery item not found.")
        if item.get("expense_id"):
            raise conflict("DUPLICATE_GROCERY_EXPENSE", "Grocery purchase already converted to an expense.")

        expense_id: str | None = None
        if body.create_expense:
            exp = self._finance.create_expense(
                household_id=household_id,
                user=user,
                body=ExpenseCreateRequest(
                    title=f"Grocery: {item['name']}",
                    category="Groceries",
                    paid_by_uid=user.uid,
                    amount_paise=body.actual_price_paise,
                    split_mode="EQUAL",
                ),
                idempotency_key=f"grocery_purchase_{grocery_id}",
            )
            expense_id = exp["id"]

        updated = {
            **item,
            "status": "PURCHASED",
            "actual_price_paise": body.actual_price_paise,
            "purchased_by_uid": user.uid,
            "expense_id": expense_id,
            "updated_at": utc_now().isoformat(),
        }
        self._store.set_doc(f"households/{household_id}/groceries/{grocery_id}", updated)
        return updated

    # --- Household Inventory ---
    def add_inventory_item(self, household_id: str, uid: str, body: InventoryCreateRequest) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        iid = str(uuid.uuid4())
        now = utc_now().isoformat()
        doc = {
            "id": iid,
            "household_id": household_id,
            "name": body.name,
            "category": body.category,
            "quantity": body.quantity,
            "unit": body.unit,
            "min_threshold": body.min_threshold,
            "expiry_date": body.expiry_date,
            "is_low_stock": body.quantity <= body.min_threshold,
            "updated_at": now,
        }
        self._store.set_doc(f"households/{household_id}/inventory/{iid}", doc)
        return doc

    def adjust_inventory(
        self,
        household_id: str,
        item_id: str,
        uid: str,
        body: InventoryAdjustRequest,
    ) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        now = utc_now().isoformat()

        def _tx(tx: TransactionContext) -> dict[str, Any]:
            item = tx.get_doc(f"households/{household_id}/inventory/{item_id}")
            if not item:
                raise not_found("INVENTORY_NOT_FOUND", "Inventory item not found.")
            new_qty = item["quantity"] + body.delta_quantity
            if new_qty < 0:
                raise bad_request("INSUFFICIENT_STOCK", "Stock quantity cannot become negative.")
            updated = {
                **item,
                "quantity": new_qty,
                "is_low_stock": new_qty <= item["min_threshold"],
                "updated_at": now,
            }
            tx.set_doc(f"households/{household_id}/inventory/{item_id}", updated)
            tx.set_doc(
                f"households/{household_id}/inventory_transactions/{uuid.uuid4()}",
                {
                    "inventory_item_id": item_id,
                    "uid": uid,
                    "delta_quantity": body.delta_quantity,
                    "reason": body.reason,
                    "created_at": now,
                },
            )
            return updated

        return self._store.run_transaction(_tx)

    def list_low_stock_inventory(self, household_id: str, uid: str) -> list[dict[str, Any]]:
        self._house.require_active_member(household_id, uid)
        items = self._store.query_collection(f"households/{household_id}/inventory", limit=100)
        return [i for i in items if i["quantity"] <= i["min_threshold"]]

    # --- Deterministic Availability-Aware Task Rotation ---
    def _pick_available_assignee(
        self,
        household_id: str,
        rotation_order: list[str],
        due_date: str,
        start_idx: int = 0,
    ) -> tuple[str, int]:
        if not rotation_order:
            raise bad_request("EMPTY_ROTATION", "Task rotation order cannot be empty.")
        att_docs = self._store.query_collection(
            f"households/{household_id}/attendance",
            filters=[("date", "==", due_date)],
            limit=50,
        )
        away_uids = {d["uid"] for d in att_docs if d.get("status") in ("AWAY", "TRAVELLING")}
        n = len(rotation_order)
        for offset in range(n):
            idx = (start_idx + offset) % n
            candidate = rotation_order[idx]
            if candidate not in away_uids:
                return candidate, idx
        # Fallback to start_idx if everyone is away
        return rotation_order[start_idx % n], start_idx % n

    def create_task(self, household_id: str, uid: str, body: TaskCreateRequest) -> dict[str, Any]:
        household = self._house.require_active_member(household_id, uid)
        order = body.rotation_order or household.get("member_uids", [])
        assignee, idx = self._pick_available_assignee(household_id, order, body.due_date, start_idx=0)
        tid = str(uuid.uuid4())
        now = utc_now().isoformat()
        doc = {
            "id": tid,
            "household_id": household_id,
            "title": body.title,
            "task_type": body.task_type,
            "due_date": body.due_date,
            "rotation_order": order,
            "current_rotation_idx": idx,
            "assigned_to_uid": assignee,
            "status": "PENDING",
            "completed_at": None,
            "created_at": now,
        }
        self._store.set_doc(f"households/{household_id}/tasks/{tid}", doc)
        return doc

    def rotate_task(self, household_id: str, task_id: str, uid: str, next_due_date: str) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        task = self._store.get_doc(f"households/{household_id}/tasks/{task_id}")
        if not task:
            raise not_found("TASK_NOT_FOUND", "Task not found.")
        next_start = (task.get("current_rotation_idx", 0) + 1) % len(task["rotation_order"])
        assignee, idx = self._pick_available_assignee(household_id, task["rotation_order"], next_due_date, next_start)
        updated = {
            **task,
            "due_date": next_due_date,
            "current_rotation_idx": idx,
            "assigned_to_uid": assignee,
            "status": "PENDING",
            "completed_at": None,
        }
        self._store.set_doc(f"households/{household_id}/tasks/{task_id}", updated)
        return updated

    def complete_task(self, household_id: str, task_id: str, uid: str) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        task = self._store.get_doc(f"households/{household_id}/tasks/{task_id}")
        if not task:
            raise not_found("TASK_NOT_FOUND", "Task not found.")
        updated = {**task, "status": "COMPLETED", "completed_at": utc_now().isoformat()}
        self._store.set_doc(f"households/{household_id}/tasks/{task_id}", updated)
        return updated

    # --- Guests ---
    def register_guest(self, household_id: str, uid: str, body: GuestCreateRequest) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        gid = str(uuid.uuid4())
        doc = {
            "id": gid,
            "household_id": household_id,
            "invited_by_uid": uid,
            "guest_name": body.guest_name,
            "arrival_date": body.arrival_date,
            "departure_date": body.departure_date,
            "meal_participation": body.meal_participation,
            "created_at": utc_now().isoformat(),
        }
        self._store.set_doc(f"households/{household_id}/guests/{gid}", doc)
        return doc

    def list_guests(self, household_id: str, uid: str) -> list[dict[str, Any]]:
        self._house.require_active_member(household_id, uid)
        return self._store.query_collection(f"households/{household_id}/guests", limit=50)

    # --- Maintenance ---
    def create_maintenance(self, household_id: str, uid: str, body: MaintenanceCreateRequest) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        mid = str(uuid.uuid4())
        now = utc_now().isoformat()
        doc = {
            "id": mid,
            "household_id": household_id,
            "title": body.title,
            "category": body.category,
            "description": body.description,
            "priority": body.priority,
            "status": "OPEN",
            "reported_by_uid": uid,
            "assigned_to_uid": None,
            "owner_notes": None,
            "linked_expense_id": None,
            "updated_at": now,
        }
        self._store.set_doc(f"households/{household_id}/maintenance/{mid}", doc)
        return doc

    def update_maintenance(
        self,
        household_id: str,
        ticket_id: str,
        uid: str,
        body: MaintenanceUpdateRequest,
    ) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        ticket = self._store.get_doc(f"households/{household_id}/maintenance/{ticket_id}")
        if not ticket:
            raise not_found("MAINTENANCE_NOT_FOUND", "Maintenance ticket not found.")
        updates: dict[str, Any] = {"updated_at": utc_now().isoformat()}
        for field in ("status", "assigned_to_uid", "owner_notes", "linked_expense_id"):
            val = getattr(body, field)
            if val is not None:
                updates[field] = val
        updated = {**ticket, **updates}
        self._store.set_doc(f"households/{household_id}/maintenance/{ticket_id}", updated)
        return updated
