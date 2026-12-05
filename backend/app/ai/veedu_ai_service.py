from __future__ import annotations

import json
import re
import uuid
from datetime import timedelta
from typing import Any

from app.ai.guardrails import detect_prompt_injection, enforce_daily_ai_quota, scrub_sensitive_text
from app.ai.providers import BaseAiProvider, build_configured_ai_provider
from app.core.config import settings
from app.core.errors import AppError, bad_request, conflict, forbidden, not_found
from app.core.firebase import DocumentStore, utc_now
from app.core.security import AuthenticatedUser
from app.schemas.phase3 import ExpenseCreateRequest
from app.schemas.phase4 import GroceryCreateRequest, MealAttendanceUpdateRequest
from app.services.finance_service import FinanceService
from app.services.household_ops_service import HouseholdOpsService
from app.services.household_service import HouseholdService

READ_ONLY_TOOLS = {
    "get_house_summary",
    "get_member_balance",
    "get_monthly_expenses",
    "get_meal_attendance",
    "get_grocery_stock",
    "get_pending_tasks",
    "get_member_availability",
    "get_upcoming_bills",
    "get_recipes_from_inventory",
}

WRITE_TOOLS = {
    "prepare_expense",
    "prepare_expense_split",
    "update_meal_attendance",
    "add_grocery_item",
    "update_inventory",
    "assign_household_task",
    "complete_household_task",
    "prepare_notification",
    "prepare_settlement",
}


class VeeduAiService:
    def __init__(
        self,
        store: DocumentStore,
        house_svc: HouseholdService,
        finance_svc: FinanceService,
        ops_svc: HouseholdOpsService,
        provider: BaseAiProvider | None = None,
    ) -> None:
        self._store = store
        self._house = house_svc
        self._finance = finance_svc
        self._ops = ops_svc
        self._provider = provider

    def _get_provider(self) -> BaseAiProvider:
        return self._provider or build_configured_ai_provider()

    def _detect_language(self, text: str) -> str:
        if any("\u0b80" <= ch <= "\u0bff" for ch in text):
            return "ta"
        tanglish_markers = ("pannen", "evlo", "inniku", "vara maten", "macha", "veetla", "samayikalam", "ku ")
        if any(m in text.lower() for m in tanglish_markers):
            return "tanglish"
        return "en"

    def get_status(self) -> dict[str, Any]:
        """Non-billable AI configuration status; never exposes secrets."""
        return {
            "ai_enabled": settings.ai_enabled,
            "provider": settings.ai_provider,
            "model": settings.gemini_model,
            "configured": bool(settings.gemini_api_key.strip()),
            "allow_paid_fallback": settings.ai_allow_paid_fallback,
            "max_output_tokens": settings.ai_max_output_tokens,
            "daily_request_limit": settings.ai_daily_request_limit,
        }

    def _parse_intent_from_llm(self, message: str, history: list[dict[str, str]] | None = None) -> dict[str, Any]:
        provider = self._get_provider()
        system_prompt = (
            "You are Veedu AI for Namba Veedu household app. Understand English, Tamil, and Tanglish. "
            "Return ONLY valid JSON with keys: tool_name, parameters, reply_text. "
            f"Allowed read tools: {sorted(READ_ONLY_TOOLS)}. Allowed write tools: {sorted(WRITE_TOOLS)}. "
            "Never output SQL or fabricate balances. For expenses, extract amount_paise as integer (INR * 100)."
        )
        msgs: list[dict[str, str]] = [{"role": "system", "content": system_prompt}]
        for turn in (history or [])[-6:]:
            role = turn.get("role", "user")
            content = scrub_sensitive_text(str(turn.get("content", "")))
            if content:
                msgs.append({"role": role, "content": content})
        msgs.append({"role": "user", "content": scrub_sensitive_text(message)})
        raw = provider.chat_completion(msgs)
        match = re.search(r"\{.*\}", raw, re.DOTALL)
        if not match:
            return {"tool_name": None, "parameters": {}, "reply_text": raw.strip()}
        try:
            parsed = json.loads(match.group(0))
            if not isinstance(parsed, dict):
                return {"tool_name": None, "parameters": {}, "reply_text": raw.strip()}
            return parsed
        except json.JSONDecodeError:
            return {"tool_name": None, "parameters": {}, "reply_text": raw.strip()}

    def chat(self, household_id: str, user: AuthenticatedUser, message: str, conversation_id: str | None = None) -> dict[str, Any]:
        self._house.require_active_member(household_id, user.uid)
        detect_prompt_injection(message)
        enforce_daily_ai_quota(self._store, household_id, user.uid)

        lang = self._detect_language(message)
        conv_id = conversation_id or str(uuid.uuid4())
        now_dt = utc_now()
        now = now_dt.isoformat()
        conv_path = f"households/{household_id}/ai_conversations/{conv_id}"
        existing_conv = self._store.get_doc(conv_path) or {}
        history: list[dict[str, str]] = list(existing_conv.get("history") or [])

        parsed = self._parse_intent_from_llm(message, history=history)
        tool_name = parsed.get("tool_name")
        params = parsed.get("parameters") or {}
        reply_text = parsed.get("reply_text") or ""

        updated_history = (history + [{"role": "user", "content": scrub_sensitive_text(message)}, {"role": "assistant", "content": reply_text}])[-6:]
        self._store.set_doc(
            conv_path,
            {"id": conv_id, "household_id": household_id, "uid": user.uid, "history": updated_history, "updated_at": now},
            merge=True,
        )

        if tool_name in READ_ONLY_TOOLS:
            tool_result = self._execute_read_tool(household_id, user.uid, tool_name)
            return {
                "conversation_id": conv_id,
                "language_detected": lang,
                "reply": reply_text or "Here is your verified household data.",
                "tool_name": tool_name,
                "data": tool_result,
                "action_preview": None,
            }

        if tool_name in WRITE_TOOLS:
            preview = self.preview_action(household_id, user, tool_name, params, conv_id)
            return {
                "conversation_id": conv_id,
                "language_detected": lang,
                "reply": reply_text or "Please review and confirm this action.",
                "tool_name": tool_name,
                "data": None,
                "action_preview": preview,
            }

        return {
            "conversation_id": conv_id,
            "language_detected": lang,
            "reply": reply_text or "Enna help venum macha?",
            "tool_name": None,
            "data": None,
            "action_preview": None,
        }

    def preview_action(
        self,
        household_id: str,
        user: AuthenticatedUser,
        tool_name: str,
        params: dict[str, Any],
        conversation_id: str | None = None,
    ) -> dict[str, Any]:
        self._house.require_active_member(household_id, user.uid)
        if tool_name not in WRITE_TOOLS:
            raise bad_request("UNSUPPORTED_AI_TOOL", f"Unsupported write tool: {tool_name}")
        action_id = str(uuid.uuid4())
        now_dt = utc_now()
        expires_at = (now_dt + timedelta(minutes=15)).isoformat()
        summary = f"Confirm {tool_name}: {json.dumps(params)}"
        action_doc = {
            "id": action_id,
            "household_id": household_id,
            "uid": user.uid,
            "ai_conversation_id": conversation_id,
            "tool_name": tool_name,
            "parameters_json": params,
            "preview_summary": summary,
            "status": "PENDING",
            "executed_entity_id": None,
            "created_at": now_dt.isoformat(),
            "expires_at": expires_at,
            "confirmed_at": None,
        }
        self._store.set_doc(f"households/{household_id}/ai_action_requests/{action_id}", action_doc)
        return {
            "action_id": action_id,
            "tool_name": tool_name,
            "parameters": params,
            "preview_summary": summary,
            "requires_confirmation": True,
            "expires_at": expires_at,
            "status": "PENDING",
        }

    def parse_receipt_text(self, household_id: str, user: AuthenticatedUser, ocr_text: str) -> dict[str, Any]:
        self._house.require_active_member(household_id, user.uid)
        detect_prompt_injection(ocr_text)
        enforce_daily_ai_quota(self._store, household_id, user.uid)
        scrubbed = scrub_sensitive_text(ocr_text)
        provider = self._get_provider()
        system_prompt = (
            "Extract receipt fields from OCR text as strict JSON with keys: "
            "merchant_name (str), receipt_date (str|null), total_paise (int), tax_paise (int), "
            "suggested_category (str), line_items (list of {name, quantity, price_paise}). "
            "Convert rupee amounts to integer paise (INR * 100)."
        )
        raw = provider.chat_completion(
            [
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": scrubbed},
            ]
        )
        match = re.search(r"\{.*\}", raw, re.DOTALL)
        if not match:
            raise AppError(422, "RECEIPT_PARSE_FAILED", "Could not extract structured fields from OCR text.")
        try:
            parsed = json.loads(match.group(0))
        except json.JSONDecodeError as exc:
            raise AppError(422, "RECEIPT_PARSE_INVALID_JSON", "Invalid JSON returned for receipt.") from exc
        total_paise = max(0, int(parsed.get("total_paise") or 0))
        items = parsed.get("line_items") or []
        item_sum = sum(int(i.get("price_paise") or 0) for i in items if isinstance(i, dict))
        warnings: list[str] = []
        if total_paise > 0 and item_sum > 0 and abs(total_paise - item_sum) > 100:
            warnings.append(f"TOTAL_MISMATCH: Line items sum ({item_sum}p) differs from total ({total_paise}p).")
        return {
            "merchant_name": str(parsed.get("merchant_name") or "Unknown Merchant"),
            "receipt_date": parsed.get("receipt_date"),
            "total_paise": total_paise,
            "tax_paise": max(0, int(parsed.get("tax_paise") or 0)),
            "suggested_category": str(parsed.get("suggested_category") or "Groceries"),
            "line_items": items,
            "warnings": warnings,
        }

    def _execute_read_tool(self, household_id: str, uid: str, tool_name: str) -> dict[str, Any]:
        if tool_name == "get_member_balance":
            bal = self._finance.compute_member_balances(household_id, uid)
            return {"my_balance_paise": bal["balances_paise"].get(uid, 0), "all_balances": bal["balances_paise"]}
        if tool_name == "get_monthly_expenses":
            exps = self._finance.list_expenses(household_id, uid)
            total = sum(e["amount_paise"] for e in exps if e.get("status") == "ACTIVE")
            return {"total_paise": total, "count": len(exps)}
        if tool_name == "get_grocery_stock":
            return {
                "groceries": self._ops.list_groceries(household_id, uid),
                "low_stock": self._ops.list_low_stock_inventory(household_id, uid),
            }
        if tool_name == "get_meal_attendance":
            return {"meal_attendance": self._ops.list_meal_attendance(household_id, uid)}
        if tool_name == "get_member_availability":
            return {"attendance": self._ops.list_attendance(household_id, uid)}
        if tool_name == "get_recipes_from_inventory":
            return {
                "groceries": self._ops.list_groceries(household_id, uid),
                "low_stock": self._ops.list_low_stock_inventory(household_id, uid),
            }
        return {"household": self._house.get_household(household_id, uid)}

    def confirm_action(self, household_id: str, action_id: str, user: AuthenticatedUser) -> dict[str, Any]:
        self._house.require_active_member(household_id, user.uid)
        action = self._store.get_doc(f"households/{household_id}/ai_action_requests/{action_id}")
        if not action:
            raise not_found("AI_ACTION_NOT_FOUND", "AI action preview not found.")
        if action["uid"] != user.uid:
            raise forbidden("AI_ACTION_OWNER_ONLY", "Only the requesting member can confirm this AI action.")
        if action["status"] != "PENDING":
            raise conflict("AI_ACTION_ALREADY_PROCESSED", f"Action is already {action['status']}.")
        expires_at = action.get("expires_at")
        if expires_at and utc_now().isoformat() > expires_at:
            self._store.set_doc(f"households/{household_id}/ai_action_requests/{action_id}", {**action, "status": "EXPIRED"})
            raise conflict("AI_ACTION_EXPIRED", "This AI action preview has expired. Please request a new preview.")

        tool = action["tool_name"]
        params = action["parameters_json"]
        entity_id: str | None = None

        if tool == "prepare_expense":
            exp = self._finance.create_expense(
                household_id,
                user,
                ExpenseCreateRequest(
                    title=params.get("title", "AI Expense"),
                    category=params.get("category", "Other"),
                    paid_by_uid=user.uid,
                    amount_paise=int(params["amount_paise"]),
                    split_mode=params.get("split_mode", "EQUAL"),
                ),
                idempotency_key=f"ai_action_{action_id}",
            )
            entity_id = exp["id"]
        elif tool == "update_meal_attendance":
            res = self._ops.update_meal_attendance(
                household_id,
                user.uid,
                MealAttendanceUpdateRequest(
                    meal_date=params.get("meal_date", utc_now().strftime("%Y-%m-%d")),
                    meal_type=params.get("meal_type", "DINNER"),
                    is_attending=bool(params.get("is_attending", False)),
                ),
            )
            entity_id = res["id"]
        elif tool == "add_grocery_item":
            res = self._ops.add_grocery(
                household_id,
                user.uid,
                GroceryCreateRequest(name=params["name"], quantity=float(params.get("quantity", 1)), unit=params.get("unit", "pcs")),
            )
            entity_id = res["id"]
        else:
            raise AppError(400, "UNSUPPORTED_AI_TOOL", f"Tool {tool} execution not supported.")

        now = utc_now().isoformat()
        updated = {**action, "status": "EXECUTED", "executed_entity_id": entity_id, "confirmed_at": now}
        self._store.set_doc(f"households/{household_id}/ai_action_requests/{action_id}", updated)
        self._store.set_doc(
            f"households/{household_id}/audit_logs/{uuid.uuid4()}",
            {
                "actor_uid": user.uid,
                "actor_type": "AI_CONFIRMED",
                "action": f"AI_{tool.upper()}",
                "entity_type": "ai_action",
                "entity_id": entity_id or action_id,
                "summary": action["preview_summary"],
                "created_at": now,
            },
        )
        return updated

    def reject_action(self, household_id: str, action_id: str, user: AuthenticatedUser) -> dict[str, Any]:
        self._house.require_active_member(household_id, user.uid)
        action = self._store.get_doc(f"households/{household_id}/ai_action_requests/{action_id}")
        if not action:
            raise not_found("AI_ACTION_NOT_FOUND", "AI action preview not found.")
        if action["uid"] != user.uid:
            raise forbidden("AI_ACTION_OWNER_ONLY", "Only the requesting member can reject this AI action.")
        updated = {**action, "status": "REJECTED", "confirmed_at": utc_now().isoformat()}
        self._store.set_doc(f"households/{household_id}/ai_action_requests/{action_id}", updated)
        return updated
