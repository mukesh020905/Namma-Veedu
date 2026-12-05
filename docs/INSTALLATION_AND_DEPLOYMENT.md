# NAMBA VEEDU — Installation & Deployment Guide

## 1. Prerequisites
- **Firebase Project (Spark Free Plan):** Enable **Authentication** (Email/Password + Google Sign-In) and **Cloud Firestore**.
- **Hugging Face Token (`HF_TOKEN`):** Optional for Veedu AI, Whisper ASR, and Receipt Vision (`huggingface_hub` Inference Providers).
- **Google Drive OAuth 2.0 (Optional):** Web/Android OAuth client with `https://www.googleapis.com/auth/drive.file` scope.
- **Docker & Docker Compose** for backend deployment.

## 2. Backend Deployment (Docker Compose + HTTPS)
1. Copy `.env.example` to `backend/.env` and fill in `FIREBASE_PROJECT_ID`, `GOOGLE_APPLICATION_CREDENTIALS`, `HF_TOKEN`, and optional Drive/WhatsApp/Telegram keys.
2. Deploy Firestore Security Rules and Indexes:
   ```bash
   firebase deploy --only firestore
   ```
3. Place TLS certificates (`fullchain.pem`, `privkey.pem`) in `docker/certs/`.
4. Start the stack:
   ```bash
   docker compose up -d --build
   ```
5. Verify health endpoint: `GET https://<host>/health`.

## 3. Android Installation
1. Place `google-services.json` in `android/app/` (for live Firebase Auth & Firestore).
2. Install the generated APK on an Android 8.0+ device:
   - Debug APK: `android/app/build/outputs/apk/debug/app-debug.apk`
   - Release APK: `android/app/build/outputs/apk/release/app-release-unsigned.apk` (sign with your release keystore via `apksigner` before Play Store distribution).
