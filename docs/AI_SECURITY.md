# Veedu AI Security & Privacy Controls

1. **No Direct DB Writes by AI:** Gemini never accesses Cloud Firestore directly; all mutations go through validated FastAPI business services after explicit user confirmation.
2. **Confirmation Binding & Expiry:** Action previews (`ai_action_requests`) are bound to `(household_id, uid, tool_name, parameters_json)` with a 15-minute `expires_at` TTL and idempotency key `ai_action_{action_id}`.
3. **Prompt Injection & PII Scrubbing:** `detect_prompt_injection()` blocks SQL/override/key-exfiltration patterns (`400 PROMPT_INJECTION_DETECTED`). `scrub_sensitive_text()` redacts Bearer tokens, Gemini keys (`AIza...`), passwords/PINs/OTPs, and UPI IDs before calling Gemini.
4. **Free-Tier Cost Controls:**
   - `AI_ALLOW_PAID_FALLBACK=false` blocks non-approved models (`400 AI_MODEL_NOT_APPROVED`).
   - `AI_MAX_OUTPUT_TOKENS=512` and bounded 6-turn conversation history.
   - Daily per-user (`ai_daily_request_limit`) and household-level quotas (`429 AI_DAILY_LIMIT_REACHED` / `AI_HOUSEHOLD_LIMIT_REACHED`).
5. **Credential Isolation:** `GEMINI_API_KEY` stays strictly in `backend/.env` and is never exposed to Android or `/api/v1/ai/status`.
