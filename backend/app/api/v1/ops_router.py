from __future__ import annotations

from fastapi import APIRouter, Depends, Header, Query

from app.core.security import AuthenticatedUser, get_current_user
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
from app.services.household_ops_service import HouseholdOpsService

ops_router = APIRouter(prefix="/api/v1")


def get_ops_service() -> HouseholdOpsService:
    raise RuntimeError("HouseholdOpsService dependency not wired.")


@ops_router.put("/attendance/me")
def update_attendance(
    body: AttendanceUpdateRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdOpsService = Depends(get_ops_service),
):
    return {"success": True, "data": svc.update_attendance(x_household_id, user.uid, body)}


@ops_router.get("/attendance")
def list_attendance(
    x_household_id: str = Header(...),
    date: str | None = Query(default=None),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdOpsService = Depends(get_ops_service),
):
    return {"success": True, "data": svc.list_attendance(x_household_id, user.uid, date)}


@ops_router.put("/meals/attendance")
def update_meal_attendance(
    body: MealAttendanceUpdateRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdOpsService = Depends(get_ops_service),
):
    return {"success": True, "data": svc.update_meal_attendance(x_household_id, user.uid, body)}


@ops_router.get("/meals/attendance")
def list_meal_attendance(
    x_household_id: str = Header(...),
    meal_date: str | None = Query(default=None),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdOpsService = Depends(get_ops_service),
):
    return {"success": True, "data": svc.list_meal_attendance(x_household_id, user.uid, meal_date)}


@ops_router.post("/groceries")
def add_grocery(
    body: GroceryCreateRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdOpsService = Depends(get_ops_service),
):
    return {"success": True, "data": svc.add_grocery(x_household_id, user.uid, body)}


@ops_router.get("/groceries")
def list_groceries(
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdOpsService = Depends(get_ops_service),
):
    return {"success": True, "data": svc.list_groceries(x_household_id, user.uid)}


@ops_router.post("/groceries/{grocery_id}/purchase")
def purchase_grocery(
    grocery_id: str,
    body: GroceryPurchaseRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdOpsService = Depends(get_ops_service),
):
    return {"success": True, "data": svc.purchase_grocery(x_household_id, grocery_id, user, body)}


@ops_router.post("/inventory")
def add_inventory(
    body: InventoryCreateRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdOpsService = Depends(get_ops_service),
):
    return {"success": True, "data": svc.add_inventory_item(x_household_id, user.uid, body)}


@ops_router.post("/inventory/{item_id}/adjust")
def adjust_inventory(
    item_id: str,
    body: InventoryAdjustRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdOpsService = Depends(get_ops_service),
):
    return {"success": True, "data": svc.adjust_inventory(x_household_id, item_id, user.uid, body)}


@ops_router.get("/inventory/low-stock")
def low_stock_inventory(
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdOpsService = Depends(get_ops_service),
):
    return {"success": True, "data": svc.list_low_stock_inventory(x_household_id, user.uid)}


@ops_router.post("/tasks")
def create_task(
    body: TaskCreateRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdOpsService = Depends(get_ops_service),
):
    return {"success": True, "data": svc.create_task(x_household_id, user.uid, body)}


@ops_router.post("/tasks/{task_id}/rotate")
def rotate_task(
    task_id: str,
    next_due_date: str = Query(...),
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdOpsService = Depends(get_ops_service),
):
    return {"success": True, "data": svc.rotate_task(x_household_id, task_id, user.uid, next_due_date)}


@ops_router.post("/tasks/{task_id}/complete")
def complete_task(
    task_id: str,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdOpsService = Depends(get_ops_service),
):
    return {"success": True, "data": svc.complete_task(x_household_id, task_id, user.uid)}


@ops_router.post("/guests")
def register_guest(
    body: GuestCreateRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdOpsService = Depends(get_ops_service),
):
    return {"success": True, "data": svc.register_guest(x_household_id, user.uid, body)}


@ops_router.get("/guests")
def list_guests(
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdOpsService = Depends(get_ops_service),
):
    return {"success": True, "data": svc.list_guests(x_household_id, user.uid)}


@ops_router.post("/maintenance")
def create_maintenance(
    body: MaintenanceCreateRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdOpsService = Depends(get_ops_service),
):
    return {"success": True, "data": svc.create_maintenance(x_household_id, user.uid, body)}


@ops_router.patch("/maintenance/{ticket_id}")
def update_maintenance(
    ticket_id: str,
    body: MaintenanceUpdateRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: HouseholdOpsService = Depends(get_ops_service),
):
    return {"success": True, "data": svc.update_maintenance(x_household_id, ticket_id, user.uid, body)}
