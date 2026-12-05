# SECURITY DESIGN — NAMBA VEEDU

## 1. Authentication & Authorization Architecture

- **Primary Identity Provider:** Firebase Authentication (Google Sign-In + Email/Password). No duplicate password database is maintained in FastAPI or Firestore.
- **Backend Token Verification:** Every protected FastAPI endpoint verifies the `Authorization: Bearer <firebase_id_token>` header using `firebase_admin.auth.verify_id_token()`.
- **Admin SDK Privilege Warning:** Because the **Firebase Admin SDK bypasses Firestore Security Rules**, FastAPI services **must** explicitly enforce household membership, `ACTIVE` status, and `ADMIN` role checks on every operation.
- **Firestore Security Rules (`database/firestore.rules`):**
  - Authentication (`request.auth != null`) is mandatory for all reads/writes.
  - Users can only read households where `request.auth.uid in resource.data.member_uids` (or active member doc exists).
  - Financial collections (`expenses`, `expense_splits`, `settlements`, `recurring_bills`) and `audit_logs` / `user_oauth_tokens` are **write-denied** to direct Android clients (`allow write: if false;`) and must go through validated FastAPI endpoints.
  - Chat messages require membership in `conversation.member_uids`.

---

## 2. Google Drive Security (`drive.file` Scope)

- Uses **user-authorized OAuth 2.0** with minimal `https://www.googleapis.com/auth/drive.file` scope (accesses only files/folders created by NAMBA VEEDU).
- Never assumes a service account has personal Google Drive storage quota.
- Never sets `anyone` / public sharing permissions on uploaded receipts, reports, or backups.
- OAuth tokens are stored in server-only `user_oauth_tokens/{uid}` (denied in Firestore Rules) and support explicit revocation/unlinking.

---

## 3. Secrets & AI Safety

- `google-services.json` (Android client config), `.env`, Firebase service account JSON (`GOOGLE_APPLICATION_CREDENTIALS`), `GOOGLE_OAUTH_CLIENT_SECRET`, and `HF_TOKEN` are excluded from Git via `.gitignore`.
- Passwords, payment credentials, and private chat history are never sent to Hugging Face Inference Providers.
