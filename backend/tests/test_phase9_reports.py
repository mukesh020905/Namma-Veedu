from __future__ import annotations

from tests.test_phase3_finance import setup_four_member_house


def test_monthly_analytics_and_csv_pdf_report_exports():
    client, _, hid = setup_four_member_house()
    h1 = {"Authorization": "Bearer tok-1", "X-Household-Id": hid}

    client.post(
        "/api/v1/expenses",
        headers=h1,
        json={"title": "Rice & Dal", "category": "Groceries", "paid_by_uid": "uid-1", "amount_paise": 80000, "split_mode": "EQUAL"},
    )
    client.post(
        "/api/v1/expenses",
        headers=h1,
        json={"title": "Dinner", "category": "Food", "paid_by_uid": "uid-2", "amount_paise": 60000, "split_mode": "EQUAL"},
    )

    analytics = client.get("/api/v1/analytics/monthly", headers=h1)
    assert analytics.status_code == 200
    data = analytics.json()["data"]
    assert data["total_spend_paise"] == 140000
    assert data["by_category_paise"]["Groceries"] == 80000
    assert data["data_source"] == "ACTUAL_FIRESTORE_RECORDS"

    csv_resp = client.get("/api/v1/reports/export?report_type=monthly_household&format=csv", headers=h1)
    assert csv_resp.status_code == 200
    assert "Rice & Dal" in csv_resp.text and "800.00" in csv_resp.text

    pdf_resp = client.get("/api/v1/reports/export?report_type=monthly_household&format=pdf", headers=h1)
    assert pdf_resp.status_code == 200
    assert pdf_resp.content.startswith(b"%PDF-1.4")

    # Cross-household outsider blocked
    assert client.get("/api/v1/analytics/monthly", headers={"Authorization": "Bearer tok-out", "X-Household-Id": hid}).status_code == 403


def test_inventory_forecasting_requires_history_and_labels_estimates():
    client, _, hid = setup_four_member_house()
    h1 = {"Authorization": "Bearer tok-1", "X-Household-Id": hid}

    iid = client.post(
        "/api/v1/inventory",
        headers=h1,
        json={"name": "Milk", "quantity": 5.0, "unit": "L", "min_threshold": 2.0},
    ).json()["data"]["id"]

    # Insufficient data (< 2 consumptions)
    f0 = client.get("/api/v1/analytics/forecast/inventory", headers=h1).json()["data"]["forecasts"][0]
    assert f0["forecast_available"] is False
    assert f0["is_estimate"] is True

    # Add 2 consumption events -> forecast available & explicitly labeled ESTIMATE
    client.post(f"/api/v1/inventory/{iid}/adjust", headers=h1, json={"delta_quantity": -1.0, "reason": "CONSUME"})
    client.post(f"/api/v1/inventory/{iid}/adjust", headers=h1, json={"delta_quantity": -1.0, "reason": "CONSUME"})

    f1 = client.get("/api/v1/analytics/forecast/inventory", headers=h1).json()["data"]["forecasts"][0]
    assert f1["forecast_available"] is True
    assert f1["is_estimate"] is True
    assert "ESTIMATE" in f1["label"]
    assert f1["estimated_days_remaining"] == 3.0


def test_intelligent_reminders_dispatch_idempotently_for_low_stock():
    client, _, hid = setup_four_member_house()
    h1 = {"Authorization": "Bearer tok-1", "X-Household-Id": hid}

    client.post("/api/v1/inventory", headers=h1, json={"name": "Eggs", "quantity": 2.0, "unit": "pcs", "min_threshold": 4.0})

    r1 = client.post("/api/v1/notifications/intelligent-reminders", headers=h1).json()["data"]
    assert r1["low_stock_count"] == 1
    assert r1["reminders_dispatched"] == 4

    # Second run on same day prevented by idempotency
    r2 = client.post("/api/v1/notifications/intelligent-reminders", headers=h1).json()["data"]
    assert r2["reminders_dispatched"] == 0
