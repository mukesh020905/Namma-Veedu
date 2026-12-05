from __future__ import annotations

from typing import Literal
from pydantic import BaseModel, Field

ExpenseCategory = Literal[
    "Rent",
    "Groceries",
    "Food",
    "Electricity",
    "Water",
    "Wi-Fi",
    "Gas",
    "Maintenance",
    "Cleaning",
    "Household purchases",
    "Entertainment",
    "Other",
]

SplitMode = Literal["EQUAL", "CUSTOM", "PERCENTAGE", "SHARES", "MEAL_ATTENDANCE"]


class ExpenseCreateRequest(BaseModel):
    title: str = Field(min_length=2, max_length=120)
    category: ExpenseCategory
    paid_by_uid: str
    amount_paise: int = Field(gt=0)
    split_mode: SplitMode
    participant_uids: list[str] = Field(default_factory=list)
    custom_splits_paise: dict[str, int] | None = None
    percentage_basis_points: dict[str, int] | None = None
    shares: dict[str, int] | None = None
    meal_id: str | None = None
    notes: str | None = Field(default=None, max_length=500)


class ExpenseUpdateRequest(BaseModel):
    title: str | None = Field(default=None, min_length=2, max_length=120)
    category: ExpenseCategory | None = None
    notes: str | None = Field(default=None, max_length=500)


class SettlementCreateRequest(BaseModel):
    receiver_uid: str
    amount_paise: int = Field(gt=0)
    payment_method: Literal["UPI", "CASH", "BANK_TRANSFER"] = "UPI"
    upi_reference: str | None = Field(default=None, max_length=120)
    notes: str | None = Field(default=None, max_length=300)


class SettlementDisputeRequest(BaseModel):
    reason: str = Field(min_length=3, max_length=300)


class RecurringBillCreateRequest(BaseModel):
    title: str = Field(min_length=2, max_length=100)
    category: ExpenseCategory
    amount_paise: int = Field(gt=0)
    split_mode: Literal["EQUAL", "CUSTOM"] = "EQUAL"
    custom_splits_paise: dict[str, int] | None = None
    day_of_month: int = Field(ge=1, le=28)


class RecurringBillGenerateRequest(BaseModel):
    period: str = Field(pattern=r"^\d{4}-\d{2}$")
    paid_by_uid: str
