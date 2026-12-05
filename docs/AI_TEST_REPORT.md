# Veedu AI Test Report

## Automated Backend Tests (Mocked Gemini Provider)
- Command: `python -m pytest tests/ -v` (in `backend/`)
- Result: **33 passed, 0 failed, 0 skipped** in 5.36s
- Covered scenarios:
  - `GET /api/v1/ai/status` non-secret configuration check (`provider=gemini`, `model=gemini-3.1-flash-lite`, `allow_paid_fallback=false`)
  - Missing `GEMINI_API_KEY` (`503 AI_NOT_CONFIGURED`)
  - Unapproved paid model rejection (`400 AI_MODEL_NOT_APPROVED`)
  - Tanglish expense extraction -> confirmation -> audit log & idempotency (`test_ac013`)
  - Action preview -> cancel (`POST /api/v1/ai/actions/preview` & `/cancel`)
  - Prompt injection blocking (`400`), outsider household isolation (`403`), PII/Gemini key scrubbing
  - Provider outage fallback (`503`) keeping manual expense creation operational
  - Daily quota enforcement (`429`)
  - Receipt OCR text parsing with mismatch warning (`POST /api/v1/ai/receipt/parse`)

## Automated Android Unit Tests & Build
- Command: `.\gradlew.bat assembleDebug testDebugUnitTest --offline --no-daemon` (in `android/`)
- Result: **BUILD SUCCESSFUL**; **20 passed, 0 failed, 0 skipped** (`Phase1UnitTests` 4, `Phase2UnitTests` 2, `Phase3FinanceUnitTests` 4, `Phase4OpsUnitTests` 3, `Phase5ChatUnitTests` 2, `Phase6NotificationsUnitTests` 1, `Phase7AiUnitTests` 2, `Phase8MultimodalUnitTests` 1, `Phase9AnalyticsUnitTests` 1).
- APK Output: `E:\harddisk\Namma Veedu\android\app\build\outputs\apk\debug\app-debug.apk`

## Live Gemini Inference & Physical Device Verification
- **FastAPI Endpoints:** `GET /health` (`{"status":"ok","phase":9,"database":"firestore"}`), `GET /ready` (`{"status":"ready","firebase_enabled":true,"project_id":"namba-veedu"}`), `GET /api/v1/ai/status` (`configured: true`).
- **Gemini Key / Model Check:** `GEMINI_API_KEY` in `backend/.env` is 24 characters and was rejected by `generativelanguage.googleapis.com` with `400 INVALID_ARGUMENT (API_KEY_INVALID)`. Live EN/TA/Tanglish Gemini inference and free-tier model verification (`gemini-3.1-flash-lite`) are **BLOCKED** until a valid Google AI Studio key (`https://aistudio.google.com/apikey`) is placed in `backend/.env`.
- **Physical Device (`RZCWA1A9ZLZ`):** `adb devices` returned empty (`List of devices attached` with no device). Installing and testing the updated APK on-device is **BLOCKED** until the device is reconnected and USB debugging is authorized.
