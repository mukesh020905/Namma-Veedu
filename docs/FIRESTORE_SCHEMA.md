# Firestore Schema

## Root Collections
- `users/{uid}`: `uid`, `email`, `display_name`, `phone`, `preferred_language`, `active_household_id`, `household_ids`, `drive_linked`, `drive_root_folder_id`, `created_at`, `updated_at`
- `households/{hid}`: `id`, `name`, `address`, `currency`, `created_by_uid`, `member_uids`, `admin_uids`, `settings`, `is_active`, `created_at`, `updated_at`
- `household_invitations/{code}` (server-only): `code`, `household_id`, `max_uses`, `uses_count`, `expires_at`
- `user_oauth_tokens/{uid}` (server-only): `uid`, `access_token`, `refresh_token`, `scope`, `root_folder_id`, `subfolders`, `updated_at`
- `idempotency_keys/{uid_key}` (server-only): `key`, `uid`, `household_id`, `response_payload`

## Household Subcollections (`households/{hid}/...`)
- `household_members/{uid}`: `uid`, `display_name`, `email`, `role` (`ADMIN`/`MEMBER`), `status` (`ACTIVE`/`PENDING`/`REMOVED`/`LEFT`), `joined_at`
- `expenses/{id}` & `expense_splits/{id}`: integer-paise amounts, `split_mode`, `status` (`ACTIVE`/`REVERSED`)
- `settlements/{id}`: `payer_uid`, `receiver_uid`, `amount_paise`, `payment_method`, `status` (`PENDING_CONFIRMATION`/`CONFIRMED`/`DISPUTED`)
- `recurring_bills/{id}`, `groceries/{id}`, `inventory/{id}`, `tasks/{id}`, `attendance/{id}`, `meal_attendance/{id}`, `guests/{id}`, `maintenance/{id}`
- `conversations/{convId}/messages/{msgId}`, `notifications/{id}`
- `receipt_metadata/{id}`: `drive_file_id`, `drive_folder_id`, `drive_folder`, `filename`, `mime_type`, `sha256`, `sync_status`, `is_public: false`
- `drive_folders/structure`: cached Drive folder IDs for `Households/<hid>/...` and `Personal/<uid>`
- `backups/{id}`: `id`, `created_by_uid`, `status`, `checksum_sha256`, `record_counts`, `drive_json_record_id`, `drive_csv_record_id`, `created_at`
- `audit_logs/{id}`: `actor_uid`, `actor_type`, `action`, `entity_type`, `entity_id`, `summary`, `created_at`
