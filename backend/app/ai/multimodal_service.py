from __future__ import annotations

import base64
import json
import re
import uuid
from typing import Any, Protocol

from app.core.config import settings
from app.core.errors import AppError, bad_request, not_found
from app.core.firebase import DocumentStore, utc_now
from app.core.security import AuthenticatedUser
from app.schemas.phase3 import ExpenseCreateRequest
from app.schemas.phase8 import ReceiptConfirmRequest, RecipeSuggestRequest
from app.services.finance_service import FinanceService
from app.services.household_service import HouseholdService

ALLOWED_AUDIO_MIME = {"audio/wav", "audio/x-wav", "audio/mpeg", "audio/mp3", "audio/mp4", "audio/ogg"}
ALLOWED_IMAGE_MIME = {"image/jpeg", "image/png", "image/webp"}
MAX_MEDIA_BYTES = 10 * 1024 * 1024  # 10 MB


class SpeechTransport(Protocol):
    def transcribe(self, audio_bytes: bytes, mime_type: str) -> str:
        ...


class VisionTransport(Protocol):
    def extract_receipt_json(self, image_bytes: bytes, mime_type: str) -> dict[str, Any]:
        ...


class HuggingFaceSpeechTransport:
    def transcribe(self, audio_bytes: bytes, mime_type: str) -> str:
        if not settings.hf_token:
            raise AppError(503, "AI_UNAVAILABLE", "HF_TOKEN is not configured for Whisper ASR.")
        from huggingface_hub import InferenceClient

        client = InferenceClient(
            provider=settings.hf_speech_provider or "auto",
            api_key=settings.hf_token,
            timeout=settings.ai_request_timeout,
        )
        res = client.automatic_speech_recognition(audio=audio_bytes, model=settings.hf_speech_model)
        return getattr(res, "text", str(res))


class HuggingFaceVisionTransport:
    def extract_receipt_json(self, image_bytes: bytes, mime_type: str) -> dict[str, Any]:
        if not settings.hf_token:
            raise AppError(503, "AI_UNAVAILABLE", "HF_TOKEN is not configured for Receipt Vision.")
        from huggingface_hub import InferenceClient

        b64 = base64.b64encode(image_bytes).decode("ascii")
        client = InferenceClient(
            provider=settings.hf_vision_provider or "auto",
            api_key=settings.hf_token,
            timeout=settings.ai_request_timeout,
        )
        prompt = (
            "Extract receipt fields as JSON with keys: merchant_name, purchase_date, "
            "line_items (list of {name, quantity, price_paise}), tax_paise, total_paise, "
            "suggested_category, unreadable (bool)."
        )
        resp = client.chat.completions.create(
            model=settings.hf_vision_model,
            messages=[
                {
                    "role": "user",
                    "content": [
                        {"type": "image_url", "image_url": {"url": f"data:{mime_type};base64,{b64}"}},
                        {"type": "text", "text": prompt},
                    ],
                }
            ],
            max_tokens=settings.ai_max_output_tokens,
        )
        raw = resp.choices[0].message.content or "{}"
        match = re.search(r"\{.*\}", raw, re.DOTALL)
        return json.loads(match.group(0)) if match else {"unreadable": True}


class MultimodalAiService:
    def __init__(
        self,
        store: DocumentStore,
        house_svc: HouseholdService,
        finance_svc: FinanceService,
        speech_transport: SpeechTransport | None = None,
        vision_transport: VisionTransport | None = None,
    ) -> None:
        self._store = store
        self._house = house_svc
        self._finance = finance_svc
        self._speech = speech_transport or HuggingFaceSpeechTransport()
        self._vision = vision_transport or HuggingFaceVisionTransport()

    def transcribe_voice(
        self,
        household_id: str,
        uid: str,
        audio_bytes: bytes,
        mime_type: str,
    ) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        if mime_type not in ALLOWED_AUDIO_MIME:
            raise bad_request("UNSUPPORTED_AUDIO_TYPE", f"Unsupported audio MIME type: {mime_type}")
        if not audio_bytes or len(audio_bytes) > MAX_MEDIA_BYTES:
            raise bad_request("INVALID_AUDIO_SIZE", "Audio file is empty or exceeds 10 MB.")
        text = self._speech.transcribe(audio_bytes, mime_type)
        return {"transcript": text.strip(), "model": settings.hf_speech_model}

    def scan_receipt(
        self,
        household_id: str,
        uid: str,
        filename: str,
        mime_type: str,
        image_bytes: bytes,
    ) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        if mime_type not in ALLOWED_IMAGE_MIME:
            raise bad_request("UNSUPPORTED_FILE_TYPE", f"Unsupported receipt image type: {mime_type}")
        if not image_bytes or len(image_bytes) > MAX_MEDIA_BYTES:
            raise bad_request("INVALID_FILE_SIZE", "Receipt image is empty or exceeds 10 MB.")

        extracted = self._vision.extract_receipt_json(image_bytes, mime_type)
        warnings: list[str] = []
        if extracted.get("unreadable"):
            warnings.append("BLURRED_OR_UNREADABLE")
        merchant = (extracted.get("merchant_name") or "").strip()
        if not merchant:
            warnings.append("MISSING_MERCHANT")

        line_items = extracted.get("line_items") or []
        tax_paise = int(extracted.get("tax_paise") or 0)
        total_paise = int(extracted.get("total_paise") or 0)
        items_sum = sum(int(i.get("price_paise") or 0) for i in line_items)

        if total_paise <= 0:
            warnings.append("MISSING_OR_INVALID_TOTAL")
        elif line_items and (items_sum + tax_paise != total_paise):
            warnings.append("TOTAL_MISMATCH")

        receipt_id = str(uuid.uuid4())
        now = utc_now().isoformat()
        doc = {
            "id": receipt_id,
            "household_id": household_id,
            "uploaded_by_uid": uid,
            "filename": filename,
            "mime_type": mime_type,
            "file_size_bytes": len(image_bytes),
            "extraction_status": "NEEDS_REVIEW",
            "merchant_name": merchant or "Unknown Merchant",
            "purchase_date": extracted.get("purchase_date") or utc_now().strftime("%Y-%m-%d"),
            "line_items": line_items,
            "tax_paise": tax_paise,
            "total_paise": total_paise,
            "suggested_category": extracted.get("suggested_category") or "Groceries",
            "warnings": warnings,
            "confirmed_expense_id": None,
            "created_at": now,
        }
        # Never auto-save an expense; store editable preview only
        self._store.set_doc(f"households/{household_id}/receipt_documents/{receipt_id}", doc)
        return doc

    def confirm_receipt_expense(
        self,
        household_id: str,
        receipt_id: str,
        user: AuthenticatedUser,
        body: ReceiptConfirmRequest,
    ) -> dict[str, Any]:
        self._house.require_active_member(household_id, user.uid)
        doc = self._store.get_doc(f"households/{household_id}/receipt_documents/{receipt_id}")
        if not doc:
            raise not_found("RECEIPT_NOT_FOUND", "Receipt preview not found.")
        expense = self._finance.create_expense(
            household_id,
            user,
            ExpenseCreateRequest(
                title=body.title,
                category=body.category,
                paid_by_uid=user.uid,
                amount_paise=body.amount_paise,
                split_mode=body.split_mode,
                participant_uids=body.participant_uids,
                notes=body.notes or f"Receipt: {body.merchant_name}",
            ),
            idempotency_key=f"receipt_confirm_{receipt_id}",
        )
        self._store.set_doc(
            f"households/{household_id}/receipt_documents/{receipt_id}",
            {"extraction_status": "CONFIRMED", "confirmed_expense_id": expense["id"]},
            merge=True,
        )
        return {"receipt_id": receipt_id, "expense": expense}

    def suggest_recipes(
        self,
        household_id: str,
        uid: str,
        body: RecipeSuggestRequest,
    ) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        inv_items = self._store.query_collection(f"households/{household_id}/inventory", limit=100)
        available_map = {i["name"].lower(): i for i in inv_items if i.get("quantity", 0) > 0}
        allergies_lower = {a.strip().lower() for a in body.allergies if a.strip()}

        catalog = [
            {
                "recipe_name": "Tomato Rice (Thakkali Sadam)",
                "required_ingredients": ["Ponni Rice", "Tomatoes", "Cooking Oil", "Spices"],
                "steps": ["Wash rice", "Saute tomatoes & spices in oil", "Pressure cook 3 whistles"],
                "estimated_time_minutes": 25,
                "allergens": [],
            },
            {
                "recipe_name": "Bachelor Egg Bhurji & Chapati",
                "required_ingredients": ["Eggs", "Onions", "Cooking Oil", "Spices"],
                "steps": ["Chop onions", "Scramble eggs with spices", "Serve hot"],
                "estimated_time_minutes": 15,
                "allergens": ["egg", "eggs"],
            },
            {
                "recipe_name": "Peanut Chutney & Dosa",
                "required_ingredients": ["Peanuts", "Dosa Batter", "Cooking Oil"],
                "steps": ["Roast peanuts & grind chutney", "Pour crispy dosa"],
                "estimated_time_minutes": 20,
                "allergens": ["peanut", "peanuts"],
            },
        ]

        suggestions: list[dict[str, Any]] = []
        for r in catalog:
            if r["estimated_time_minutes"] > body.max_cooking_time_minutes:
                continue
            if any(al in allergies_lower for al in r["allergens"]):
                continue
            available = [
                f"{ing} ({available_map[ing.lower()]['quantity']} {available_map[ing.lower()]['unit']})"
                for ing in r["required_ingredients"]
                if ing.lower() in available_map
            ]
            missing = [ing for ing in r["required_ingredients"] if ing.lower() not in available_map]
            suggestions.append(
                {
                    "recipe_name": r["recipe_name"],
                    "required_ingredients": r["required_ingredients"],
                    "available_ingredients": available,
                    "missing_ingredients": missing,
                    "steps": r["steps"],
                    "estimated_time_minutes": r["estimated_time_minutes"],
                    "estimated_cost_paise": None,
                }
            )
        return {"recipes": suggestions, "inventory_count": len(available_map)}
