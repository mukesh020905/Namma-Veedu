# Google Gemini API Setup (Free Tier)

1. Create a free API key at: https://aistudio.google.com/apikey
2. Open `backend/.env` (git-ignored) and set:
   ```env
   AI_ENABLED=true
   AI_PROVIDER=gemini
   GEMINI_API_KEY=your_gemini_api_key_here
   GEMINI_MODEL=gemini-3.1-flash-lite
   AI_TIMEOUT_SECONDS=60
   AI_MAX_OUTPUT_TOKENS=512
   AI_MAX_RETRIES=2
   AI_ALLOW_PAID_FALLBACK=false
   AI_DAILY_REQUEST_LIMIT=50
   ```
3. Never place `GEMINI_API_KEY` in Android source code, `google-services.json`, or Git.
4. Start FastAPI:
   ```powershell
   cd "E:\harddisk\Namma Veedu\backend"
   python -m uvicorn app.main:create_app --factory --host 0.0.0.0 --port 8000 --reload
   ```
5. Verify non-secret AI status: `GET http://127.0.0.1:8000/api/v1/ai/status`
6. Note: Verify `gemini-3.1-flash-lite` free-tier quota availability in your Google AI Studio project; do not enable paid billing unless intended.
