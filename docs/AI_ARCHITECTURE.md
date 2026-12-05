# Veedu AI Architecture

## Overview
Veedu AI integrates the **Google Gemini API** (free-tier `gemini-3.1-flash-lite` via the official `google-genai` Python SDK) behind the FastAPI backend (`backend/app/ai/`). All Hugging Face (`huggingface_hub`), Ollama, and local LLM hosting infrastructure has been removed.

## Technology Stack
- **LLM Provider:** Google Gemini API (`google-genai` SDK)
- **Preferred Model:** `gemini-3.1-flash-lite` (`AI_ALLOW_PAID_FALLBACK=false`)
- **Orchestration:** Python FastAPI (`backend/app/api/v1/ai_router.py`, `backend/app/ai/veedu_ai_service.py`)
- **Voice Input / Output:** Android `SpeechRecognizer` (`en-IN`, `ta-IN`) and `TextToSpeech`
- **Receipt OCR:** On-device Google ML Kit Text Recognition (`Latin` script) + CameraX / Capture -> scrubbed text sent to `POST /api/v1/ai/receipt/parse`
- **Auth & Persistence:** Firebase Authentication + Cloud Firestore (`namba-veedu`)

## Secure Action Workflow
1. User speaks or types in English, Tamil, or Tanglish on Android.
2. Android sends Firebase ID token (`Authorization: Bearer <token>`) and `X-Household-Id` to FastAPI.
3. FastAPI verifies Firebase token, active household membership, prompt-injection guardrails, and daily per-user + household quotas.
4. `VeeduAiService` scrubs sensitive tokens/passwords/UPI IDs and calls `GeminiAiProvider` for intent extraction.
5. Read-only intents (`get_member_balance`, `get_monthly_expenses`, `get_grocery_stock`, etc.) execute deterministic backend services.
6. Write intents (`prepare_expense`, `update_meal_attendance`, `add_grocery_item`) create a 15-minute expiring `PENDING` action preview in Firestore.
7. Only after explicit user confirmation (`POST /api/v1/ai/actions/{id}/confirm`) does FastAPI re-verify membership/ownership and execute the underlying business service transaction.
