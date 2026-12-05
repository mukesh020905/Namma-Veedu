from __future__ import annotations

import io
import struct
import wave
from typing import Any
from fastapi.testclient import TestClient

from app.core.firebase import InMemoryDocumentStore
from app.main import create_app
from tests.test_phase3_finance import FakeTokenVerifier


def _make_sample_wav_bytes() -> bytes:
    buf = io.BytesIO()
    with wave.open(buf, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(16000)
        wf.writeframes(struct.pack("<160h", *([0] * 160)))
    return buf.getvalue()


class MockSpeechTransport:
    def transcribe(self, audio_bytes: bytes, mime_type: str) -> str:
        return "Groceries ku 500 rupees spend pannen."


class MockVisionTransport:
    def __init__(self, mode: str = "valid") -> None:
        self.mode = mode

    def extract_receipt_json(self, image_bytes: bytes, mime_type: str) -> dict[str, Any]:
        if self.mode == "mismatch":
            return {
                "merchant_name": "Local Kirana",
                "purchase_date": "2026-12-05",
                "line_items": [{"name": "Rice", "quantity": 1, "price_paise": 30000}],
                "tax_paise": 0,
                "total_paise": 45000,  # 300 != 450
                "suggested_category": "Groceries",
                "unreadable": False,
            }
        return {
            "merchant_name": "D-Mart Chennai",
            "purchase_date": "2026-12-05",
            "line_items": [
                {"name": "Ponni Rice", "quantity": 1, "price_paise": 35000},
                {"name": "Cooking Oil", "quantity": 1, "price_paise": 14000},
            ],
            "tax_paise": 1000,
            "total_paise": 50000,
            "suggested_category": "Groceries",
            "unreadable": False,
        }


def setup_mm_app(vision_mode: str = "valid"):
    store = InMemoryDocumentStore()
    app = create_app(
        token_verifier=FakeTokenVerifier(),
        store=store,
        speech_transport=MockSpeechTransport(),
        vision_transport=MockVisionTransport(mode=vision_mode),
    )
    client = TestClient(app)
    hid = client.post("/api/v1/households", json={"name": "Vision House"}, headers={"Authorization": "Bearer tok-1"}).json()["data"]["id"]
    return client, store, hid


def test_whisper_voice_sample_and_validation():
    client, _, hid = setup_mm_app()
    h1 = {"Authorization": "Bearer tok-1", "X-Household-Id": hid}

    wav_bytes = _make_sample_wav_bytes()
    r = client.post("/api/v1/ai/voice", headers=h1, files={"file": ("sample.wav", wav_bytes, "audio/wav")})
    assert r.status_code == 200
    assert r.json()["data"]["transcript"] == "Groceries ku 500 rupees spend pannen."

    # Reject unsupported audio type
    bad = client.post("/api/v1/ai/voice", headers=h1, files={"file": ("bad.txt", b"hello", "text/plain")})
    assert bad.status_code == 400


def test_ac015_receipt_scan_preview_mismatch_warnings_and_confirm():
    # 1. Valid receipt -> NEEDS_REVIEW (not auto-saved) -> confirm creates expense
    client, _, hid = setup_mm_app("valid")
    h1 = {"Authorization": "Bearer tok-1", "X-Household-Id": hid}
    scan = client.post(
        "/api/v1/receipts/scan",
        headers=h1,
        files={"file": ("dmart.jpg", b"\xff\xd8\xff\xe0fakejpeg", "image/jpeg")},
    )
    assert scan.status_code == 200
    data = scan.json()["data"]
    assert data["extraction_status"] == "NEEDS_REVIEW"
    assert data["warnings"] == []
    assert data["total_paise"] == 50000
    assert len(client.get("/api/v1/expenses", headers=h1).json()["data"]) == 0

    conf = client.post(
        f"/api/v1/receipts/{data['id']}/confirm",
        headers=h1,
        json={"title": "D-Mart Groceries", "merchant_name": "D-Mart Chennai", "category": "Groceries", "amount_paise": 50000},
    )
    assert conf.status_code == 200
    assert len(client.get("/api/v1/expenses", headers=h1).json()["data"]) == 1

    # 2. Mismatched / blurred receipt -> TOTAL_MISMATCH warning, zero expenses created
    client_bad, _, hid_bad = setup_mm_app("mismatch")
    h1_bad = {"Authorization": "Bearer tok-1", "X-Household-Id": hid_bad}
    scan_bad = client_bad.post(
        "/api/v1/receipts/scan",
        headers=h1_bad,
        files={"file": ("blurry.png", b"\x89PNGfake", "image/png")},
    )
    assert scan_bad.status_code == 200
    assert "TOTAL_MISMATCH" in scan_bad.json()["data"]["warnings"]
    assert len(client_bad.get("/api/v1/expenses", headers=h1_bad).json()["data"]) == 0


def test_inventory_grounded_recipe_suggestions_respect_allergies():
    client, _, hid = setup_mm_app()
    h1 = {"Authorization": "Bearer tok-1", "X-Household-Id": hid}

    client.post("/api/v1/inventory", headers=h1, json={"name": "Ponni Rice", "quantity": 2.0, "unit": "kg", "min_threshold": 1.0})
    client.post("/api/v1/inventory", headers=h1, json={"name": "Cooking Oil", "quantity": 1.0, "unit": "L", "min_threshold": 0.5})

    res = client.post(
        "/api/v1/ai/recipes/suggest",
        headers=h1,
        json={"member_count": 4, "max_cooking_time_minutes": 30, "allergies": ["eggs", "peanuts"]},
    )
    assert res.status_code == 200
    recipes = res.json()["data"]["recipes"]
    names = [r["recipe_name"] for r in recipes]
    assert "Tomato Rice (Thakkali Sadam)" in names
    assert "Bachelor Egg Bhurji & Chapati" not in names
    assert "Peanut Chutney & Dosa" not in names
    tomato_rice = next(r for r in recipes if "Tomato Rice" in r["recipe_name"])
    assert any("Ponni Rice (2.0 kg)" in a for a in tomato_rice["available_ingredients"])
    assert "Tomatoes" in tomato_rice["missing_ingredients"]
