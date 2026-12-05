# NAMBA VEEDU (நம்ப வீடு)

> **Our Home. Our Squad. Our Life.**  
> Shared Household & Bachelor Living Management Native Android Application.

## Technology Stack

- **Android:** Native Kotlin, Jetpack Compose, Material 3 (Bachelor Dark/Light Theme), MVVM + Repository, Hilt, Credential Manager (Google Sign-In), Firebase Auth, Cloud Firestore (offline persistence), CameraX, Google ML Kit Text Recognition, Android `SpeechRecognizer` & `TextToSpeech`, FCM.
- **Database & Auth:** Firebase Authentication (Email/Password + Google Sign-In) + Google Cloud Firestore (Spark Free Plan).
- **Storage & Backups:** Optional Google Drive API v3 (`drive.file` OAuth 2.0 scope, `NAMBA_VEEDU/Households/<Household_ID>/...` & `Personal/<User_ID>/`) + Application-level JSON/CSV Backup & Restore.
- **Backend:** Python FastAPI (Modular Monolith) verifying Firebase ID tokens via Firebase Admin SDK.
- **AI Inference (Optional / Deferred):** Google Gemini API (`google-genai` SDK, free-tier `gemini-3.1-flash-lite`) with confirmation-gated actions, prompt-injection guardrails, and PII scrubbing.
- **Testing:** Pytest (34 tests), JUnit (20 Android unit tests), Android Debug APK verification via ADB.

## Core Features

- **Authentication & Session Sync:** Email/Password registration & login, Google Sign-In, password reset, persisted sessions, and Demo Mode isolation.
- **Household Management:** Create/join households via invite codes, switch households, edit details, approve/remove members, leave household, and transfer ownership.
- **Financial Management:** Integer-paise (`1 INR = 100 paise`) expense splitting (Equal, Custom, Meal Attendance), simplified debt transfers, expense reversals, and recipient-confirmed UPI settlements.
- **Squad & Home Ops:** Availability status, meal attendance, deterministic task rotation, grocery-to-expense conversion, inventory tracking, guests, maintenance tickets, and house chat.
- **Google Drive & Backups:** Private (`is_public: false`) household document storage and manual JSON/CSV application backups with SHA-256 validation, restore preview, and explicit confirmation.

## Setup & Running Locally

### 1. Backend (FastAPI + Firebase Admin SDK)
1. Copy `.env.example` to `backend/.env` (git-ignored) and configure:
   - `FIREBASE_ENABLED=true`, `FIREBASE_PROJECT_ID=namba-veedu`, `GOOGLE_APPLICATION_CREDENTIALS=<path-to-service-account.json>`
   - Optional Google Drive: `GOOGLE_OAUTH_CLIENT_ID`, `GOOGLE_OAUTH_CLIENT_SECRET`, `GOOGLE_DRIVE_ENABLED=true`
   - Optional Gemini AI: `GEMINI_API_KEY=<key from https://aistudio.google.com/apikey>` (`GEMINI_MODEL=gemini-3.1-flash-lite`)
2. Install dependencies and start FastAPI:
   ```powershell
   cd "E:\harddisk\Namma Veedu\backend"
   pip install -r requirements.txt
   python -m uvicorn app.main:create_app --factory --host 0.0.0.0 --port 8000 --reload
   ```
3. Run backend tests:
   ```powershell
   python -m pytest tests/ -v
   ```

### 2. Android App (Debug Build + Physical Device)
1. Place `google-services.json` in `android/app/google-services.json` (git-ignored).
2. Build & run unit tests:
   ```powershell
   cd "E:\harddisk\Namma Veedu\android"
   .\gradlew.bat assembleDebug testDebugUnitTest --no-daemon
   ```
3. Forward port `8000` over ADB and install without clearing app data:
   ```powershell
   adb reverse tcp:8000 tcp:8000
   adb install -r app\build\outputs\apk\debug\app-debug.apk
   ```

### 3. Firestore Rules & Indexes
Deploy `database/firestore.rules` and `database/firestore.indexes.json` via:
```powershell
firebase deploy --only firestore
```

## Documentation

- [Database Architecture](docs/DATABASE_ARCHITECTURE.md) & [Firestore Schema](docs/FIRESTORE_SCHEMA.md)
- [Firestore Security](docs/FIRESTORE_SECURITY.md)
- [Authentication Flow](docs/AUTHENTICATION_FLOW.md) & [Household Management](docs/HOUSEHOLD_MANAGEMENT.md)
- [Google Drive Setup](docs/GOOGLE_DRIVE_SETUP.md) & [Google Drive Integration](docs/GOOGLE_DRIVE_INTEGRATION.md)
- [Backup & Restore](docs/BACKUP_RESTORE.md)
- [Veedu AI Architecture](docs/AI_ARCHITECTURE.md), [Gemini Setup](docs/GEMINI_SETUP.md), [AI API Reference](docs/AI_API_REFERENCE.md), & [AI Security](docs/AI_SECURITY.md)
- [Test Report](docs/TEST_REPORT.md) & [Known Issues](docs/KNOWN_ISSUES.md)
