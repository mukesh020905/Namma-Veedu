from __future__ import annotations

import time
from typing import Any, Protocol

from app.core.config import settings
from app.core.errors import AppError


class BaseAiProvider(Protocol):
    def chat_completion(
        self,
        messages: list[dict[str, str]],
        max_tokens: int = 1024,
        timeout: int = 120,
    ) -> str:
        ...


class HuggingFaceAiProvider:
    """Primary cloud-hosted provider using huggingface_hub.InferenceClient."""

    def __init__(self) -> None:
        if not settings.hf_token:
            raise AppError(503, "AI_UNAVAILABLE", "HF_TOKEN is not configured on the backend.")

    def chat_completion(
        self,
        messages: list[dict[str, str]],
        max_tokens: int = 1024,
        timeout: int = 120,
    ) -> str:
        from huggingface_hub import InferenceClient

        client = InferenceClient(
            provider=settings.hf_llm_provider or "auto",
            api_key=settings.hf_token,
            timeout=timeout,
        )
        last_exc: Exception | None = None
        for attempt in range(3):
            try:
                resp = client.chat.completions.create(
                    model=settings.hf_llm_model,
                    messages=messages,
                    max_tokens=min(max_tokens, settings.ai_max_output_tokens),
                )
                return resp.choices[0].message.content or ""
            except Exception as exc:
                last_exc = exc
                time.sleep(0.1 * (2**attempt))
        raise AppError(503, "AI_UNAVAILABLE", f"Hugging Face provider error: {last_exc}")


class OllamaAiProvider:
    """Optional self-hosted Ollama HTTP provider when AI_PROVIDER=ollama."""

    def __init__(self, base_url: str = "http://localhost:11434", model: str = "qwen2.5:7b") -> None:
        self._base_url = base_url.rstrip("/")
        self._model = model

    def chat_completion(
        self,
        messages: list[dict[str, str]],
        max_tokens: int = 1024,
        timeout: int = 120,
    ) -> str:
        import httpx

        try:
            resp = httpx.post(
                f"{self._base_url}/api/chat",
                json={"model": self._model, "messages": messages, "stream": False},
                timeout=float(timeout),
            )
            if resp.status_code >= 400:
                raise AppError(503, "AI_UNAVAILABLE", f"Ollama error {resp.status_code}")
            return resp.json().get("message", {}).get("content", "")
        except AppError:
            raise
        except Exception as exc:
            raise AppError(503, "AI_UNAVAILABLE", f"Ollama unreachable: {exc}") from exc


def build_configured_ai_provider() -> BaseAiProvider:
    if not settings.ai_enabled:
        raise AppError(503, "AI_DISABLED", "Veedu AI is currently disabled.")
    if settings.ai_provider.lower() == "ollama":
        return OllamaAiProvider()
    return HuggingFaceAiProvider()
