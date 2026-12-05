# AI INTEGRATION DESIGN — VEEDU AI (HUGGING FACE INFERENCE PROVIDERS)

## 1. Architectural Principles

1. **Cloud-Hosted via Hugging Face Inference Providers:** Primary AI inference uses the official `huggingface_hub` Python SDK (`InferenceClient`) with `provider="auto"` (or explicit `:cheapest` / `:fastest` / partner routing). **Ollama, local GPU servers, and local model downloads are NOT required.**
2. **Backend-Only Credentials:** Android clients communicate exclusively with the FastAPI backend. `HF_TOKEN` is stored only in backend `.env` and is never exposed to Android clients.
3. **Deterministic Core Logic:** Expense math, bill splitting, debt simplification, rent reminders, grocery threshold alerts, task rotation, and notification scheduling use **deterministic backend logic**—never LLMs.
4. **Zero Raw SQL / Zero Hallucinated Records:** Veedu AI only accesses household data through controlled, RBAC-checked backend tools.
5. **Human-in-the-Loop Confirmation:** Financial writes, settlements, deletions, bulk updates, and outbound messages generate a structured **Action Preview** requiring explicit user confirmation.
6. **Graceful Degradation:** When `AI_ENABLED=false` or Hugging Face is unavailable/rate-limited, all core household workflows continue working 100%, and the AI UI displays a clear temporary-unavailability message (never fake AI responses).
7. **Multilingual:** Supports **English**, **Tamil (தமிழ்)**, and **Tanglish**.

---

## 2. Verified Hugging Face Models & Capabilities

| Capability | Recommended Model | Fallback / Alternative | SDK Call | Notes & Verification |
| :--- | :--- | :--- | :--- | :--- |
| **LLM (Chat, Intent, Recipes, Summaries)** | `Qwen/Qwen2.5-72B-Instruct` or `Qwen/Qwen2.5-7B-Instruct` | `meta-llama/Llama-3.3-70B-Instruct`, `mistralai/Mistral-Small-24B-Instruct-2501` | `client.chat.completions.create(..., model=HF_LLM_MODEL)` | Verified on HF Inference Providers (`provider="auto"`). Strong Tamil/English/Tanglish & JSON output. |
| **Speech-to-Text (ASR)** | `openai/whisper-large-v3-turbo` | `openai/whisper-small` (if hosted by active partner) | `client.automatic_speech_recognition(audio=..., model=HF_SPEECH_MODEL)` | Verified serverless ASR on HF Inference Providers; supports Tamil & English. |
| **Receipt Vision (OCR/Extraction)** | `Qwen/Qwen2.5-VL-7B-Instruct` | Larger Qwen2.5-VL variants | `client.chat.completions.create` with `image_url` | Verified multimodal VLM on HF Inference Providers for receipt/document understanding. |
| **Analytics Forecasting** | Deterministic moving average / statistical baseline | Optional future external forecasting | N/A (Backend Python) | No paid/local forecasting model required by default. |

### Pricing, Rate Limits & Cost Control
- **HF Pricing Model:** Free HF accounts do **not** include monthly credits for third-party Inference Providers (requires pay-as-you-go credits or HF PRO at \$9/month which includes \$2.00/month credits, billed at zero markup). Paid services will **not** be activated without explicit user approval.
- **Rate Limits:** Governed by underlying partner providers (returns HTTP `429` when exceeded).

---

## 3. Environment Configuration

```env
AI_ENABLED=true
AI_PROVIDER=huggingface
HF_TOKEN=
HF_LLM_MODEL=Qwen/Qwen2.5-7B-Instruct
HF_LLM_PROVIDER=auto
HF_SPEECH_MODEL=openai/whisper-large-v3-turbo
HF_SPEECH_PROVIDER=auto
HF_VISION_MODEL=Qwen/Qwen2.5-VL-7B-Instruct
HF_VISION_PROVIDER=auto
AI_REQUEST_TIMEOUT=120
AI_MAX_OUTPUT_TOKENS=1024
AI_DAILY_REQUEST_LIMIT=50
```

---

## 4. Modular AI Service Architecture

- `BaseAiProvider` (abstract interface so alternative providers can be plugged in later without touching domain services).
- `HuggingFaceAiProvider`: wraps `InferenceClient(provider=..., api_key=HF_TOKEN, timeout=AI_REQUEST_TIMEOUT)` with exponential backoff retries on `429`/`503`.
- Dedicated services:
  - `LlmChatService` (EN/TA/Tanglish conversation & categorization)
  - `SpeechToTextService` (voice -> text)
  - `ReceiptVisionService` (receipt image -> structured preview)
  - `IntentExtractionService` (Pydantic-validated JSON intent & parameters)
  - `AiToolExecutor` (17 controlled tools + confirmation gate)
  - `RecipeService` (inventory-grounded, allergy-safe recipes)
  - `AnalyticsInsightService` (monthly summaries from real DB aggregates)

### Cost Control & Guardrails
- **Per-User & Per-Household Daily Quota:** Tracked in Redis/PostgreSQL (`AI_DAILY_REQUEST_LIMIT=50` default).
- **Token Cap:** `max_tokens <= AI_MAX_OUTPUT_TOKENS` (`1024`).
- **Response Caching:** Redis cache for repeated read-only summaries/recipes (short TTL).
- **PII & Secret Filtering:** Strip passwords, tokens, payment credentials, and unrelated private chat history before sending prompts to Hugging Face.
