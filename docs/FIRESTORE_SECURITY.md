# Firestore Security

Defined in `database/firestore.rules`:
- **Authentication Required:** Every rule checks `request.auth != null`.
- **Self-Only Profile:** `users/{uid}` readable only by `uid`; `drive_linked` cannot be forged by client writes.
- **Server-Only Collections:** `user_oauth_tokens`, `idempotency_keys`, and `household_invitations` deny all client reads/writes (`allow read, write: if false`).
- **Household Isolation:** `isHouseholdMember(householdId)` checks `request.auth.uid in householdDoc(householdId).data.member_uids`.
- **Financial & Backup Lockdown:** `expenses`, `expense_splits`, `settlements`, `recurring_bills`, `receipt_metadata`, `drive_folders` are read-only to members (`allow write: if false`). `audit_logs` and `backups` are readable only by `isHouseholdAdmin(householdId)`.
