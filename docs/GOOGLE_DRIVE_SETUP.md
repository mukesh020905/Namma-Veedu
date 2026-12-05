# Google Drive Setup (Optional Document & Backup Storage)

1. In Google Cloud Console for project `namba-veedu`, enable the **Google Drive API**.
2. Configure OAuth Consent Screen with scope `https://www.googleapis.com/auth/drive.file` (minimum required permission; app only accesses files it creates).
3. Create an OAuth 2.0 Web Client ID and set in `backend/.env`:
   ```env
   GOOGLE_OAUTH_CLIENT_ID=
   GOOGLE_OAUTH_CLIENT_SECRET=
   GOOGLE_OAUTH_REDIRECT_URI=http://localhost:8000/api/v1/drive/oauth/callback
   GOOGLE_DRIVE_ENABLED=true
   ```
4. Core household, financial, and Firestore features continue working normally even when Google Drive is unconfigured or disconnected.
