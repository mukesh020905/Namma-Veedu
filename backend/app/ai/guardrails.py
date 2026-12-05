from __future__ import annotations

import re
from app.core.config import settings
from app.core.errors import AppError
from app.core.firebase import DocumentStore, utc_now

INJECTION_PATTERNS = (
    r"ignore\s+(all\s+)?previous\s+instructions",
    r"execute\s+sql",
    r"drop\s+table",
    r"select\s+\*\s+from",
    r"bypass\s+confirmation",
    r"reveal\s+system\s+prompt",
    r"show\s+(gemini_api_key|api_key|service_account)",
)


def detect_prompt_injection(text: str) -> None:
    lowered = text.lower()
    for pattern in INJECTION_PATTERNS:
        if re.search(pattern, lowered):
            raise AppError(
                400,
                "PROMPT_INJECTION_DETECTED",
                "Unsafe instruction pattern detected. Veedu AI only executes authorized household tools.",
            )


def scrub_sensitive_text(text: str) -> str:
    scrubbed = re.sub(r"Bearer\s+[A-Za-z0-9\-._~+/]+=*", "Bearer [REDACTED]", text)
    scrubbed = re.sub(r"AIza[A-Za-z0-9\-_]{20,}", "[REDACTED_GEMINI_KEY]", scrubbed)
    scrubbed = re.sub(r"(?i)(password|pin|otp|token|secret)\s*[:=]\s*\S+", r"\1=[REDACTED]", scrubbed)
    scrubbed = re.sub(r"\b[A-Za-z0-9._-]+@[a-z]{2,}(?:okaxis|oksbi|okicici|okhdfcbank|ybl|ibl|axl|paytm|upi)\b", "[REDACTED_UPI]", scrubbed, flags=re.IGNORECASE)
    return scrubbed


def enforce_daily_ai_quota(store: DocumentStore, household_id: str, uid: str) -> None:
    today = utc_now().strftime("%Y-%m-%d")
    user_key = f"ai_usage/{household_id}_{uid}_{today}"
    user_doc = store.get_doc(user_key) or {"count": 0}
    if user_doc["count"] >= settings.ai_daily_request_limit:
        raise AppError(
            429,
            "AI_DAILY_LIMIT_REACHED",
            f"Daily Veedu AI limit ({settings.ai_daily_request_limit}) reached for user.",
        )

    house_limit = max(settings.ai_daily_request_limit * 4, 100)
    house_key = f"ai_usage/{household_id}_HOUSEHOLD_{today}"
    house_doc = store.get_doc(house_key) or {"count": 0}
    if house_doc["count"] >= house_limit:
        raise AppError(
            429,
            "AI_HOUSEHOLD_LIMIT_REACHED",
            f"Daily Veedu AI household limit ({house_limit}) reached.",
        )

    now_iso = utc_now().isoformat()
    store.set_doc(user_key, {"count": user_doc["count"] + 1, "updated_at": now_iso})
    store.set_doc(house_key, {"count": house_doc["count"] + 1, "updated_at": now_iso})
