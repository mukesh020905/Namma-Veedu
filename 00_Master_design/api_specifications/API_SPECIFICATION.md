# API SPECIFICATION — NAMBA VEEDU

**Base Path:** `/api/v1`  
**Auth Scheme:** `Authorization: Bearer <firebase_id_token>` (Verified via Firebase Admin SDK `auth.verify_id_token`)  
**Headers:** `X-Household-Id: <household_id>`, `X-Idempotency-Key: <uuid>` (for mutating/financial endpoints).

---

## 1. Phase 2 Implemented Endpoint Groups

| Group | Endpoints | Description |
| :--- | :--- | :--- |
| `/auth` | `POST /session` | Verify Firebase ID token, upsert `users/{uid}` in Firestore, return user profile & households |
| `/users` | `GET /me`, `PATCH /me` | Get/update authenticated user's profile, language, and `active_household_id` |
| `/households` | `POST /`, `GET /`, `GET /{id}`, `PATCH /{id}`, `POST /join`, `POST /{id}/invitations`, `PATCH /{id}/settings` | Create household, list user's households, generate invite code, join via code, update settings (Admin) |
| `/members` | `GET /`, `POST /{uid}/approve`, `PATCH /{uid}/role`, `DELETE /{uid}` | List household members, approve pending member (Admin), change role (Admin), remove member (Admin) |
| `/drive` | `GET /oauth/url`, `POST /oauth/callback`, `DELETE /oauth/unlink`, `POST /upload`, `GET /files/{file_id}`, `GET /files/{file_id}/download` | Optional Google Drive API v3 (`drive.file` scope) OAuth linking, `NAMBA_VEEDU/` folder management, file upload/download/metadata |

## 2. Planned Endpoint Groups (Phases 3–9)
- **Phase 3:** `/expenses`, `/settlements`, `/bills` (atomic Firestore transactions + integer paise)
- **Phase 4:** `/attendance`, `/meals`, `/groceries`, `/inventory`, `/tasks`, `/maintenance`, `/guests`
- **Phase 5–6:** `/conversations`, `/messages`, `/notifications`, `/webhooks` (FCM, WhatsApp, Telegram)
- **Phase 7–9:** `/ai`, `/receipts`, `/reports`
