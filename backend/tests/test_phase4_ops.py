from __future__ import annotations

from tests.test_phase3_finance import setup_four_member_house


def test_ac008_grocery_purchase_converts_to_expense_without_duplicates():
    client, _, hid = setup_four_member_house()
    h1 = {"Authorization": "Bearer tok-1", "X-Household-Id": hid}

    g = client.post(
        "/api/v1/groceries",
        headers=h1,
        json={"name": "Ponni Rice 10kg", "category": "Grains", "quantity": 10, "unit": "kg", "estimated_price_paise": 65000},
    )
    assert g.status_code == 200
    gid = g.json()["data"]["id"]

    p1 = client.post(
        f"/api/v1/groceries/{gid}/purchase",
        headers=h1,
        json={"actual_price_paise": 64000, "create_expense": True},
    )
    assert p1.status_code == 200
    assert p1.json()["data"]["status"] == "PURCHASED"
    assert p1.json()["data"]["expense_id"] is not None

    # Second purchase conversion blocked with 409
    p2 = client.post(
        f"/api/v1/groceries/{gid}/purchase",
        headers=h1,
        json={"actual_price_paise": 64000, "create_expense": True},
    )
    assert p2.status_code == 409


def test_ac009_deterministic_task_rotation_skips_away_member():
    client, _, hid = setup_four_member_house()
    h1 = {"Authorization": "Bearer tok-1", "X-Household-Id": hid}
    h2 = {"Authorization": "Bearer tok-2", "X-Household-Id": hid}

    # uid-2 is marked AWAY on 2026-12-06
    att = client.put(
        "/api/v1/attendance/me",
        headers=h2,
        json={"date": "2026-12-06", "status": "AWAY", "expected_return_date": "2026-12-08"},
    )
    assert att.status_code == 200

    # Create cooking task with rotation [uid-1, uid-2, uid-3] -> starts at uid-1
    t = client.post(
        "/api/v1/tasks",
        headers=h1,
        json={"title": "Dinner Cooking", "task_type": "COOKING", "due_date": "2026-12-05", "rotation_order": ["uid-1", "uid-2", "uid-3"]},
    )
    assert t.status_code == 200
    tid = t.json()["data"]["id"]
    assert t.json()["data"]["assigned_to_uid"] == "uid-1"

    # Rotate for 2026-12-06 -> skips uid-2 (AWAY) and assigns uid-3!
    rot = client.post(f"/api/v1/tasks/{tid}/rotate?next_due_date=2026-12-06", headers=h1)
    assert rot.status_code == 200
    assert rot.json()["data"]["assigned_to_uid"] == "uid-3"


def test_inventory_low_stock_and_negative_stock_rejected():
    client, _, hid = setup_four_member_house()
    h1 = {"Authorization": "Bearer tok-1", "X-Household-Id": hid}

    item = client.post(
        "/api/v1/inventory",
        headers=h1,
        json={"name": "Cooking Oil", "category": "Kitchen", "quantity": 2.0, "unit": "L", "min_threshold": 1.0},
    )
    assert item.status_code == 200
    iid = item.json()["data"]["id"]

    # Consume 1.5 L -> 0.5 L left -> low stock
    adj = client.post(
        f"/api/v1/inventory/{iid}/adjust",
        headers=h1,
        json={"delta_quantity": -1.5, "reason": "CONSUME"},
    )
    assert adj.status_code == 200
    assert adj.json()["data"]["is_low_stock"] is True

    low = client.get("/api/v1/inventory/low-stock", headers=h1).json()["data"]
    assert len(low) == 1 and low[0]["id"] == iid

    # Cannot consume more than available
    neg = client.post(
        f"/api/v1/inventory/{iid}/adjust",
        headers=h1,
        json={"delta_quantity": -1.0, "reason": "CONSUME"},
    )
    assert neg.status_code == 400


def test_meals_guests_maintenance_and_cross_household_isolation():
    client, _, hid = setup_four_member_house()
    h1 = {"Authorization": "Bearer tok-1", "X-Household-Id": hid}
    h_out = {"Authorization": "Bearer tok-out", "X-Household-Id": hid}

    # Meal attendance
    m = client.put(
        "/api/v1/meals/attendance",
        headers=h1,
        json={"meal_date": "2026-12-05", "meal_type": "DINNER", "is_attending": True, "guest_count": 1},
    )
    assert m.status_code == 200

    # Guest registration
    g = client.post(
        "/api/v1/guests",
        headers=h1,
        json={"guest_name": "Suresh", "arrival_date": "2026-12-05", "departure_date": "2026-12-06", "meal_participation": ["DINNER"]},
    )
    assert g.status_code == 200

    # Maintenance ticket lifecycle
    mt = client.post(
        "/api/v1/maintenance",
        headers=h1,
        json={"title": "Kitchen Sink Leak", "category": "PLUMBING", "priority": "HIGH"},
    )
    assert mt.status_code == 200
    mid = mt.json()["data"]["id"]
    upd = client.patch(
        f"/api/v1/maintenance/{mid}",
        headers=h1,
        json={"status": "IN_PROGRESS", "owner_notes": "Plumber scheduled for tomorrow 10 AM"},
    )
    assert upd.status_code == 200
    assert upd.json()["data"]["status"] == "IN_PROGRESS"

    # Outsider blocked from all ops endpoints
    assert client.get("/api/v1/groceries", headers=h_out).status_code == 403
    assert client.get("/api/v1/guests", headers=h_out).status_code == 403
    assert client.post("/api/v1/maintenance", headers=h_out, json={"title": "Hack", "category": "OTHER"}).status_code == 403
