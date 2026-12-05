from __future__ import annotations

from typing import Literal
from pydantic import BaseModel, Field

AvailabilityStatus = Literal["AT_HOME", "AWAY", "TRAVELLING"]
MealType = Literal["BREAKFAST", "LUNCH", "DINNER"]
TaskType = Literal["COOKING", "CLEANING", "DISHWASHING", "GARBAGE", "GROCERY", "CUSTOM"]
MaintenanceCategory = Literal["PLUMBING", "ELECTRICAL", "APPLIANCE", "INTERNET", "OTHER"]
MaintenanceStatus = Literal["OPEN", "IN_PROGRESS", "RESOLVED"]


class AttendanceUpdateRequest(BaseModel):
    date: str = Field(pattern=r"^\d{4}-\d{2}-\d{2}$")
    status: AvailabilityStatus
    expected_return_date: str | None = Field(default=None, pattern=r"^\d{4}-\d{2}-\d{2}$")
    notes: str | None = Field(default=None, max_length=200)


class MealAttendanceUpdateRequest(BaseModel):
    meal_date: str = Field(pattern=r"^\d{4}-\d{2}-\d{2}$")
    meal_type: MealType
    is_attending: bool
    guest_count: int = Field(default=0, ge=0, le=10)


class GroceryCreateRequest(BaseModel):
    name: str = Field(min_length=1, max_length=100)
    category: str = Field(default="General", max_length=50)
    quantity: float = Field(gt=0)
    unit: str = Field(default="pcs", max_length=20)
    estimated_price_paise: int = Field(default=0, ge=0)
    priority: Literal["LOW", "MEDIUM", "HIGH"] = "MEDIUM"


class GroceryPurchaseRequest(BaseModel):
    actual_price_paise: int = Field(gt=0)
    create_expense: bool = True


class InventoryCreateRequest(BaseModel):
    name: str = Field(min_length=1, max_length=100)
    category: str = Field(default="Kitchen", max_length=50)
    quantity: float = Field(ge=0)
    unit: str = Field(min_length=1, max_length=20)
    min_threshold: float = Field(ge=0)
    expiry_date: str | None = None


class InventoryAdjustRequest(BaseModel):
    delta_quantity: float
    reason: Literal["RESTOCK", "CONSUME", "ADJUSTMENT", "EXPIRED"] = "CONSUME"


class TaskCreateRequest(BaseModel):
    title: str = Field(min_length=2, max_length=120)
    task_type: TaskType
    due_date: str = Field(pattern=r"^\d{4}-\d{2}-\d{2}$")
    rotation_order: list[str] = Field(default_factory=list)


class GuestCreateRequest(BaseModel):
    guest_name: str = Field(min_length=1, max_length=80)
    arrival_date: str = Field(pattern=r"^\d{4}-\d{2}-\d{2}$")
    departure_date: str = Field(pattern=r"^\d{4}-\d{2}-\d{2}$")
    meal_participation: list[MealType] = Field(default_factory=list)


class MaintenanceCreateRequest(BaseModel):
    title: str = Field(min_length=2, max_length=120)
    category: MaintenanceCategory
    description: str = Field(default="", max_length=500)
    priority: Literal["LOW", "MEDIUM", "HIGH"] = "MEDIUM"


class MaintenanceUpdateRequest(BaseModel):
    status: MaintenanceStatus | None = None
    assigned_to_uid: str | None = None
    owner_notes: str | None = Field(default=None, max_length=500)
    linked_expense_id: str | None = None
