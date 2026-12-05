# NAMBA VEEDU (நம்ப வீடு)

> **Our Home. Our Squad. Our Life.**  
> AI-Powered Bachelor & Shared Household Management Native Android Application.

## Technology Stack

- **Android:** Native Kotlin, Jetpack Compose, Material 3 (Bachelor Dark/Light Theme), MVVM + Repository, Hilt, Firebase Auth, Cloud Firestore (offline persistence), Room (where needed), CameraX, FCM.
- **Database & Auth:** Firebase Authentication + Google Cloud Firestore (no PostgreSQL server required).
- **Storage & Backups:** Optional Google Drive API v3 (`drive.file` OAuth 2.0 scope, `NAMBA_VEEDU/` folder hierarchy).
- **Backend:** Python FastAPI (Modular Monolith) verifying Firebase ID tokens via Firebase Admin SDK.
- **AI Inference:** Cloud-hosted **Hugging Face Inference Providers** via `huggingface_hub` (`InferenceClient`, `provider="auto"`).
- **Testing & Deployment:** Pytest, Pytest-BDD, JUnit, Compose UI Testing, Firebase Emulator Suite, Docker.

## Manual Firebase & Google Drive Setup

1. **Firebase Project:** Create a Firebase project, enable **Authentication** (Email/Password + Google Sign-In) and **Cloud Firestore** (Free Spark plan).
2. **Android Config:** Download `google-services.json` from Firebase Console and place it in `android/app/google-services.json` (git-ignored).
3. **Backend Service Account:** Generate a Firebase Admin SDK JSON key, save it outside Git, and set `FIREBASE_PROJECT_ID` and `GOOGLE_APPLICATION_CREDENTIALS` in `backend/.env`.
4. **Deploy Rules & Indexes:** Deploy `database/firestore.rules` and `database/firestore.indexes.json` via `firebase deploy --only firestore`.
5. **Optional Google Drive:** Create OAuth 2.0 Web/Android credentials in Google Cloud Console with `drive.file` scope, set `GOOGLE_OAUTH_CLIENT_ID`, `GOOGLE_OAUTH_CLIENT_SECRET`, and `GOOGLE_DRIVE_ENABLED=true` in `backend/.env`.
