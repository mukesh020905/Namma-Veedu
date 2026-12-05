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
    r"show\s+hf_token",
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
    scrubbed = re.sub(r"hf_[A-Za-z0-9]{10,}", "[REDACTED_HF_TOKEN]", scrubbed)
    scrubbed = re.sub(r"(?i)(password|pin|otp)\s*[:=]\s*\S+", r"\1=[REDACTED]", scrubbed)
    return scrubbed


def enforce_daily_ai_quota(store: DocumentStore, household_id: str, uid: str) -> None:
    today = utc_now().strftime("%Y-%m-%d")
    key = f"ai_usage/{household_id}_{uid}_{today}"
    doc = store.get_doc(key) or {"count": 0}
    if doc["count"] >= settings.ai_daily_request_limit:
        raise AppError(
            429,
            "AI_DAILY_LIMIT_REACHED",
            f"Daily Veedu AI limit ({settings.ai_daily_request_limit}) reached.",
        )
    store.set_doc(key, {"count": doc["count"] + 1, "updated_at": utc_now().isoformat()})
