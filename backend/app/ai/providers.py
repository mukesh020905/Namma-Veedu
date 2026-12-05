from __future__ import annotations

import time
from typing import Protocol

from app.core.config import settings
from app.core.errors import AppError

ALLOWED_FREE_TIER_MODELS = {
    "gemini-3.1-flash-lite",
    "gemini-2.5-flash-lite",
    "gemini-2.5-flash",
    "gemini-2.0-flash-lite",
    "gemini-2.0-flash",
}


class BaseAiProvider(Protocol):
    def chat_completion(
        self,
        messages: list[dict[str, str]],
        max_tokens: int = 512,
        timeout: int = 60,
    ) -> str:
        ...


class GeminiAiProvider:
    """Google Gemini API provider using the official google-genai SDK."""

    def __init__(self, api_key: str | None = None, model: str | None = None) -> None:
        self._api_key = (api_key if api_key is not None else settings.gemini_api_key).strip()
        self._model = (model or settings.gemini_model).strip()
        if not self._api_key:
            raise AppError(
                503,
                "AI_NOT_CONFIGURED",
                "GEMINI_API_KEY is not configured. Create a free key at https://aistudio.google.com/apikey",
            )
        if not settings.ai_allow_paid_fallback and self._model not in ALLOWED_FREE_TIER_MODELS:
            raise AppError(
                400,
                "AI_MODEL_NOT_APPROVED",
                f"Model '{self._model}' is not in the approved free-tier allowlist and AI_ALLOW_PAID_FALLBACK=false.",
            )

    def chat_completion(
        self,
        messages: list[dict[str, str]],
        max_tokens: int = 512,
        timeout: int = 60,
    ) -> str:
        from google import genai
        from google.genai import types

        system_parts = [m["content"] for m in messages if m.get("role") == "system" and m.get("content")]
        user_parts = [
            f"{m.get('role', 'user').upper()}: {m['content']}"
            for m in messages
            if m.get("role") != "system" and m.get("content")
        ]
        prompt_text = "\n\n".join(user_parts)
        effective_timeout_ms = max(1, min(timeout, settings.ai_timeout_seconds)) * 1000
        effective_max_tokens = min(max_tokens, settings.ai_max_output_tokens)

        client = genai.Client(
            api_key=self._api_key,
            http_options=types.HttpOptions(timeout=effective_timeout_ms),
        )
        config = types.GenerateContentConfig(
            system_instruction="\n".join(system_parts) if system_parts else None,
            max_output_tokens=effective_max_tokens,
            temperature=0.2,
        )

        last_exc: Exception | None = None
        retries = max(0, min(settings.ai_max_retries, 3))
        for attempt in range(retries + 1):
            try:
                resp = client.models.generate_content(
                    model=self._model,
                    contents=prompt_text,
                    config=config,
                )
                text = getattr(resp, "text", None) or ""
                if not text.strip():
                    raise AppError(502, "AI_EMPTY_RESPONSE", "Gemini returned an empty response.")
                return text
            except AppError:
                raise
            except Exception as exc:
                last_exc = exc
                msg = str(exc).lower()
                if "api key" in msg or "permission_denied" in msg or "401" in msg or "403" in msg:
                    raise AppError(503, "AI_INVALID_KEY", "Gemini API key is invalid or unauthorized.") from exc
                if "quota" in msg or "resource_exhausted" in msg or "429" in msg:
                    if attempt >= retries:
                        raise AppError(429, "AI_QUOTA_EXHAUSTED", "Gemini free-tier quota or rate limit reached.") from exc
                if "timeout" in msg or "timed out" in msg or "deadline" in msg:
                    if attempt >= retries:
                        raise AppError(504, "AI_TIMEOUT", "Gemini request timed out.") from exc
                if attempt < retries:
                    time.sleep(0.2 * (2**attempt))

        raise AppError(503, "AI_UNAVAILABLE", f"Gemini provider unavailable: {type(last_exc).__name__}")


def build_configured_ai_provider() -> BaseAiProvider:
    if not settings.ai_enabled:
        raise AppError(503, "AI_DISABLED", "Veedu AI is currently disabled.")
    if settings.ai_provider.lower() != "gemini":
        raise AppError(503, "AI_PROVIDER_UNSUPPORTED", f"Unsupported AI_PROVIDER '{settings.ai_provider}'. Expected 'gemini'.")
    return GeminiAiProvider()
