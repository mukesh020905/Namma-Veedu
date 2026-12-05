# Known Issues & Pending Configurations

1. **Veedu AI (Deferred):** `POST /api/v1/ai/chat` returns `503 AI_INVALID_KEY` because `GEMINI_API_KEY` in `backend/.env` is currently an invalid 24-character key. Core household, financial, Firestore, Drive, and backup features operate independently without Gemini.
2. **Google Drive OAuth (`GOOGLE_OAUTH_CLIENT_ID`):** Not configured in `backend/.env`; live browser OAuth linking requires client ID/secret in `backend/.env`, while Drive endpoints and folder/upload/download/backup logic are verified via automated tests.
3. **Live Device Multi-Account Verification:** Automated backend tests verify multi-user household isolation and ownership transfer; interactive two-account UI testing on physical devices requires manual sign-in with two Firebase accounts.
