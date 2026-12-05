# Application-Level Backup & Restore

> **Important:** This is an **application-level backup & export** (JSON + CSV), not a paid GCP managed Firestore export.

- **Export (`POST /api/v1/backups/export`):** Admin-only. Exports sanitized household data (members, expenses, splits, settlements, bills, groceries, tasks) to JSON and expenses to CSV. Excludes `access_token`, `refresh_token`, `password`, `api_key`, `gemini_api_key`, and `private_key`. Computes SHA-256 checksum to prevent duplicate exports. Uploads to Drive `Backups/` if Drive is linked, or stores metadata in Firestore `households/{hid}/backups` if Drive is unlinked.
- **History (`GET /api/v1/backups`):** Admin-only list of backups with timestamps and record counts.
- **Restore Preview (`POST /api/v1/backups/{id}/restore-preview`):** Validates SHA-256 checksum and reports new vs duplicate records without mutating Firestore.
- **Restore Confirm (`POST /api/v1/backups/{id}/restore-confirm`):** Requires `{"confirm": true}` and admin permissions; restores only missing non-duplicate records and writes a `BACKUP_RESTORED` audit log.
