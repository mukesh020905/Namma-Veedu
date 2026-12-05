from __future__ import annotations

from fastapi import APIRouter, Depends, Header, Query

from app.core.security import AuthenticatedUser, get_current_user
from app.schemas.phase3 import (
    ExpenseCreateRequest,
    ExpenseUpdateRequest,
    RecurringBillCreateRequest,
    RecurringBillGenerateRequest,
    SettlementCreateRequest,
    SettlementDisputeRequest,
)
from app.services.finance_service import FinanceService

finance_router = APIRouter(prefix="/api/v1")


def get_finance_service() -> FinanceService:
    raise RuntimeError("FinanceService dependency not wired.")


@finance_router.post("/expenses")
def create_expense(
    body: ExpenseCreateRequest,
    x_household_id: str = Header(...),
    x_idempotency_key: str | None = Header(default=None),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: FinanceService = Depends(get_finance_service),
):
    return {"success": True, "data": svc.create_expense(x_household_id, user, body, x_idempotency_key)}


@finance_router.get("/expenses")
def list_expenses(
    x_household_id: str = Header(...),
    category: str | None = Query(default=None),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: FinanceService = Depends(get_finance_service),
):
    return {"success": True, "data": svc.list_expenses(x_household_id, user.uid, category)}


@finance_router.patch("/expenses/{expense_id}")
def update_expense(
    expense_id: str,
    body: ExpenseUpdateRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: FinanceService = Depends(get_finance_service),
):
    return {"success": True, "data": svc.update_expense(x_household_id, expense_id, user.uid, body)}


@finance_router.post("/expenses/{expense_id}/reverse")
def reverse_expense(
    expense_id: str,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: FinanceService = Depends(get_finance_service),
):
    return {"success": True, "data": svc.reverse_expense(x_household_id, expense_id, user.uid)}


@finance_router.get("/settlements/balances")
def get_balances(
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: FinanceService = Depends(get_finance_service),
):
    return {"success": True, "data": svc.compute_member_balances(x_household_id, user.uid)}


@finance_router.post("/settlements")
def create_settlement(
    body: SettlementCreateRequest,
    x_household_id: str = Header(...),
    x_idempotency_key: str | None = Header(default=None),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: FinanceService = Depends(get_finance_service),
):
    return {"success": True, "data": svc.create_settlement(x_household_id, user, body, x_idempotency_key)}


@finance_router.post("/settlements/{settlement_id}/confirm")
def confirm_settlement(
    settlement_id: str,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: FinanceService = Depends(get_finance_service),
):
    return {"success": True, "data": svc.confirm_settlement(x_household_id, settlement_id, user.uid)}


@finance_router.post("/settlements/{settlement_id}/dispute")
def dispute_settlement(
    settlement_id: str,
    body: SettlementDisputeRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: FinanceService = Depends(get_finance_service),
):
    return {"success": True, "data": svc.dispute_settlement(x_household_id, settlement_id, user.uid, body)}


@finance_router.post("/bills")
def create_bill(
    body: RecurringBillCreateRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: FinanceService = Depends(get_finance_service),
):
    return {"success": True, "data": svc.create_recurring_bill(x_household_id, user.uid, body)}


@finance_router.post("/bills/{bill_id}/generate")
def generate_bill_expense(
    bill_id: str,
    body: RecurringBillGenerateRequest,
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: FinanceService = Depends(get_finance_service),
):
    return {"success": True, "data": svc.generate_recurring_bill_expense(x_household_id, bill_id, user, body)}
