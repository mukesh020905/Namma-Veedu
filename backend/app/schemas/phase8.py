from __future__ import annotations

from typing import Any
from pydantic import BaseModel, Field

from app.schemas.phase3 import ExpenseCategory, SplitMode


class ReceiptLineItem(BaseModel):
    name: str
    quantity: float = 1.0
    price_paise: int = Field(ge=0)


class ReceiptConfirmRequest(BaseModel):
    title: str = Field(min_length=2, max_length=120)
    merchant_name: str = Field(min_length=1, max_length=120)
    category: ExpenseCategory
    amount_paise: int = Field(gt=0)
    split_mode: SplitMode = "EQUAL"
    participant_uids: list[str] = Field(default_factory=list)
    notes: str | None = None


class RecipeSuggestRequest(BaseModel):
    member_count: int = Field(default=4, ge=1, le=20)
    meal_preference: str = Field(default="South Indian", max_length=60)
    max_cooking_time_minutes: int = Field(default=45, ge=5, le=240)
    budget_paise: int | None = Field(default=None, gt=0)
    allergies: list[str] = Field(default_factory=list)
