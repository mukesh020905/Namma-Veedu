from __future__ import annotations

from typing import Any
from fastapi.testclient import TestClient

from app.core.firebase import InMemoryDocumentStore
from app.main import create_app


class FakeTokenVerifier:
    def verify_id_token(self, token: str) -> dict[str, Any]:
        users = {
            "tok-1": {"uid": "uid-1", "email": "u1@nv.app", "name": "Karthik"},
            "tok-2": {"uid": "uid-2", "email": "u2@nv.app", "name": "Arjun"},
            "tok-3": {"uid": "uid-3", "email": "u3@nv.app", "name": "Vignesh"},
            "tok-4": {"uid": "uid-4", "email": "u4@nv.app", "name": "Praveen"},
            "tok-out": {"uid": "uid-out", "email": "out@nv.app", "name": "Outsider"},
        }
        if token not in users:
            raise ValueError("Bad token")
        return users[token]


def setup_four_member_house() -> tuple[TestClient, InMemoryDocumentStore, str]:
    store = InMemoryDocumentStore()
    app = create_app(token_verifier=FakeTokenVerifier(), store=store)
    client = TestClient(app)

    hid = client.post(
        "/api/v1/households",
        json={"name": "T-Nagar Boys"},
        headers={"Authorization": "Bearer tok-1"},
    ).json()["data"]["id"]

    code = client.post(
        f"/api/v1/households/{hid}/invitations",
        json={"max_uses": 5},
        headers={"Authorization": "Bearer tok-1"},
    ).json()["data"]["code"]

    for tok, uid in [("tok-2", "uid-2"), ("tok-3", "uid-3"), ("tok-4", "uid-4")]:
        client.post("/api/v1/households/join", json={"invitation_code": code}, headers={"Authorization": f"Bearer {tok}"})
        client.post(f"/api/v1/members/{uid}/approve", headers={"Authorization": "Bearer tok-1", "X-Household-Id": hid})

    return client, store, hid


def test_ac003_equal_expense_splitting_four_members():
    client, _, hid = setup_four_member_house()
    # Rs. 800 = 80000 paise
    resp = client.post(
        "/api/v1/expenses",
        headers={"Authorization": "Bearer tok-1", "X-Household-Id": hid, "X-Idempotency-Key": "exp-800"},
        json={
            "title": "Weekly Groceries",
            "category": "Groceries",
            "paid_by_uid": "uid-1",
            "amount_paise": 80000,
            "split_mode": "EQUAL",
        },
    )
    assert resp.status_code == 200
    splits = resp.json()["data"]["splits"]
    assert splits == {"uid-1": 20000, "uid-2": 20000, "uid-3": 20000, "uid-4": 20000}

    bal = client.get("/api/v1/settlements/balances", headers={"Authorization": "Bearer tok-1", "X-Household-Id": hid}).json()["data"]
    assert bal["balances_paise"]["uid-1"] == 60000
    assert bal["balances_paise"]["uid-2"] == -20000
    assert bal["balances_paise"]["uid-3"] == -20000
    assert bal["balances_paise"]["uid-4"] == -20000


def test_ac004_custom_split_mismatch_rejected_422():
    client, _, hid = setup_four_member_house()
    resp = client.post(
        "/api/v1/expenses",
        headers={"Authorization": "Bearer tok-1", "X-Household-Id": hid},
        json={
            "title": "Mismatched Bill",
            "category": "Other",
            "paid_by_uid": "uid-1",
            "amount_paise": 50000,
            "split_mode": "CUSTOM",
            "custom_splits_paise": {"uid-1": 25000, "uid-2": 24900},  # 499.00 != 500.00
        },
    )
    assert resp.status_code == 422


def test_ac005_idempotent_expense_creation_prevents_duplicates():
    client, _, hid = setup_four_member_house()
    headers = {"Authorization": "Bearer tok-1", "X-Household-Id": hid, "X-Idempotency-Key": "retry-key-1"}
    payload = {
        "title": "Wi-Fi Bill",
        "category": "Wi-Fi",
        "paid_by_uid": "uid-1",
        "amount_paise": 100000,
        "split_mode": "EQUAL",
    }
    r1 = client.post("/api/v1/expenses", headers=headers, json=payload)
    r2 = client.post("/api/v1/expenses", headers=headers, json=payload)
    assert r1.status_code == 200 and r2.status_code == 200
    assert r1.json()["data"]["id"] == r2.json()["data"]["id"]
    listed = client.get("/api/v1/expenses", headers={"Authorization": "Bearer tok-1", "X-Household-Id": hid}).json()["data"]
    assert len(listed) == 1


def test_ac006_upi_settlement_requires_recipient_confirmation():
    client, _, hid = setup_four_member_house()
    client.post(
        "/api/v1/expenses",
        headers={"Authorization": "Bearer tok-1", "X-Household-Id": hid},
        json={
            "title": "Dinner",
            "category": "Food",
            "paid_by_uid": "uid-1",
            "amount_paise": 80000,
            "split_mode": "EQUAL",
        },
    )

    # uid-2 initiates UPI settlement of Rs. 200 (20000 paise) to uid-1
    st = client.post(
        "/api/v1/settlements",
        headers={"Authorization": "Bearer tok-2", "X-Household-Id": hid, "X-Idempotency-Key": "settle-1"},
        json={"receiver_uid": "uid-1", "amount_paise": 20000, "payment_method": "UPI", "upi_reference": "UPI12345"},
    )
    assert st.status_code == 200
    assert st.json()["data"]["status"] == "PENDING_CONFIRMATION"
    sid = st.json()["data"]["id"]

    # Balance does NOT change before recipient confirmation
    bal_before = client.get("/api/v1/settlements/balances", headers={"Authorization": "Bearer tok-1", "X-Household-Id": hid}).json()["data"]["balances_paise"]
    assert bal_before["uid-2"] == -20000

    # Payer (uid-2) cannot self-confirm
    assert client.post(f"/api/v1/settlements/{sid}/confirm", headers={"Authorization": "Bearer tok-2", "X-Household-Id": hid}).status_code == 403

    # Recipient (uid-1) confirms
    conf = client.post(f"/api/v1/settlements/{sid}/confirm", headers={"Authorization": "Bearer tok-1", "X-Household-Id": hid})
    assert conf.status_code == 200
    assert conf.json()["data"]["status"] == "CONFIRMED"

    bal_after = client.get("/api/v1/settlements/balances", headers={"Authorization": "Bearer tok-1", "X-Household-Id": hid}).json()["data"]["balances_paise"]
    assert bal_after["uid-2"] == 0
    assert bal_after["uid-1"] == 40000


def test_ac007_meal_attendance_splitting():
    client, store, hid = setup_four_member_house()
    meal_id = "2026-12-05_DINNER"
    for uid, attending in [("uid-1", True), ("uid-2", True), ("uid-3", True), ("uid-4", False)]:
        store.set_doc(
            f"households/{hid}/meal_attendance/{meal_id}_{uid}",
            {"meal_id": meal_id, "uid": uid, "is_attending": attending},
        )

    resp = client.post(
        "/api/v1/expenses",
        headers={"Authorization": "Bearer tok-1", "X-Household-Id": hid},
        json={
            "title": "Friday Dinner",
            "category": "Food",
            "paid_by_uid": "uid-1",
            "amount_paise": 60000,  # Rs. 600
            "split_mode": "MEAL_ATTENDANCE",
            "meal_id": meal_id,
        },
    )
    assert resp.status_code == 200
    splits = resp.json()["data"]["splits"]
    assert splits == {"uid-1": 20000, "uid-2": 20000, "uid-3": 20000, "uid-4": 0}


def test_recurring_bill_prevents_duplicate_generation_and_cross_household_blocked():
    client, _, hid = setup_four_member_house()
    bill = client.post(
        "/api/v1/bills",
        headers={"Authorization": "Bearer tok-1", "X-Household-Id": hid},
        json={"title": "Monthly Rent", "category": "Rent", "amount_paise": 2000000, "split_mode": "EQUAL", "day_of_month": 5},
    )
    assert bill.status_code == 200
    bid = bill.json()["data"]["id"]

    g1 = client.post(
        f"/api/v1/bills/{bid}/generate",
        headers={"Authorization": "Bearer tok-1", "X-Household-Id": hid},
        json={"period": "2026-12", "paid_by_uid": "uid-1"},
    )
    assert g1.status_code == 200

    # Duplicate period rejected
    g2 = client.post(
        f"/api/v1/bills/{bid}/generate",
        headers={"Authorization": "Bearer tok-1", "X-Household-Id": hid},
        json={"period": "2026-12", "paid_by_uid": "uid-1"},
    )
    assert g2.status_code == 409

    # Outsider blocked
    assert client.get("/api/v1/expenses", headers={"Authorization": "Bearer tok-out", "X-Household-Id": hid}).status_code == 403
