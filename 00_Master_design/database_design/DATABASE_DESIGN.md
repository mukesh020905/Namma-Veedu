# DATABASE DESIGN — NAMBA VEEDU (CLOUD FIRESTORE)

## 1. Firestore Design Standards

- **Primary Database:** Google Firebase **Cloud Firestore** (replaces PostgreSQL; no SQL server required).
- **Document IDs:** Auto-generated UUIDs or deterministic composite keys (`{household_id}_{user_id}`).
- **Timestamps:** Firestore `SERVER_TIMESTAMP` (`created_at`, `updated_at`) on all documents.
- **Monetary Values:** Stored strictly as **integer paise** (`amount_paise: int`, 1 INR = 100 paise) — zero floating-point arithmetic.
- **Free-Tier Optimization:** Paginated queries (`limit` + cursor), household-scoped subcollections, controlled snapshot listeners, and no managed Firestore backup assumptions (application-level JSON/CSV backups exported to Google Drive).

---

## 2. Collections & Subcollections Catalog (26 Core Collections)

### Top-Level Collections
1. `users/{uid}`: `uid`, `email`, `display_name`, `phone`, `avatar_url`, `preferred_language`, `active_household_id`, `household_ids` (`array<string>`), `drive_linked` (`bool`), `drive_root_folder_id`, `created_at`, `updated_at`.
2. `household_invitations/{code}`: `code`, `household_id`, `invited_by_uid`, `expires_at`, `max_uses`, `uses_count`, `is_active`, `created_at`.
3. `device_tokens/{token_id}`: `uid`, `fcm_token`, `platform` (`ANDROID`), `is_active`, `updated_at`.
4. `notification_preferences/{uid}`: `uid`, `channels_config`, `quiet_hours_start`, `quiet_hours_end`, `timezone`, `updated_at`.
5. `idempotency_keys/{key}`: `key`, `uid`, `household_id`, `endpoint`, `response_payload`, `created_at` (prevents duplicate financial/API mutations).

### Household-Scoped Collection & Subcollections (`households/{householdId}/...`)
6. `households/{householdId}`: `id`, `name`, `address`, `avatar_url`, `currency` (`INR`), `created_by_uid`, `member_uids` (`array<string>`), `admin_uids` (`array<string>`), `settings` (`house_rules`, `cutoffs`, `playful_copy_enabled`), `is_active`, `created_at`, `updated_at`.
7. `households/{hid}/household_members/{uid}`: `uid`, `display_name`, `email`, `role` (`ADMIN`/`MEMBER`), `status` (`PENDING`/`ACTIVE`/`REMOVED`), `joined_at`, `updated_at`.
8. `households/{hid}/expenses/{expenseId}`: `id`, `title`, `category`, `paid_by_uid`, `amount_paise`, `split_mode`, `meal_id`, `receipt_id`, `status` (`ACTIVE`/`REVERSED`), `idempotency_key`, `version`, `created_by_uid`, `created_at`, `updated_at`.
9. `households/{hid}/expense_splits/{splitId}`: `expense_id`, `uid`, `share_value`, `amount_paise`, `created_at`.
10. `households/{hid}/settlements/{settlementId}`: `payer_uid`, `receiver_uid`, `amount_paise`, `status` (`PENDING_CONFIRMATION`/`CONFIRMED`/`DISPUTED`/`CANCELLED`), `upi_reference`, `idempotency_key`, `confirmed_at`, `created_at`.
11. `households/{hid}/recurring_bills/{billId}`: `title`, `category`, `amount_paise`, `split_mode`, `day_of_month`, `next_due_date`, `last_generated_period`, `is_active`, `created_at`.
12. `households/{hid}/attendance/{docId}`: `uid`, `date` (`YYYY-MM-DD`), `status` (`AT_HOME`/`AWAY`/`TRAVELLING`), `expected_return_date`, `notes`, `updated_at`.
13. `households/{hid}/meals/{mealId}`: `meal_date`, `meal_type` (`BREAKFAST`/`LUNCH`/`DINNER`), `cook_uid`, `cutoff_at`, `created_at`.
14. `households/{hid}/meal_attendance/{docId}`: `meal_id`, `uid`, `is_attending`, `guest_count`, `updated_at`.
15. `households/{hid}/groceries/{itemId}`: `name`, `category`, `quantity`, `unit`, `estimated_price_paise`, `status` (`PENDING`/`PURCHASED`), `added_by_uid`, `expense_id`, `updated_at`.
16. `households/{hid}/inventory/{itemId}`: `name`, `category`, `quantity`, `unit`, `min_threshold`, `expiry_date`, `updated_at`.
17. `households/{hid}/inventory_transactions/{txId}`: `inventory_item_id`, `uid`, `delta_quantity`, `reason`, `created_at`.
18. `households/{hid}/tasks/{taskId}`: `title`, `task_type`, `assigned_to_uid`, `due_date`, `status` (`PENDING`/`COMPLETED`/`OVERDUE`), `rotation_order`, `completed_at`, `created_at`.
19. `households/{hid}/maintenance/{ticketId}`: `title`, `category`, `priority`, `status` (`OPEN`/`IN_PROGRESS`/`RESOLVED`), `reported_by_uid`, `assigned_to_uid`, `owner_notes`, `drive_file_ids`, `linked_expense_id`, `updated_at`.
20. `households/{hid}/guests/{guestId}`: `guest_name`, `invited_by_uid`, `arrival_date`, `departure_date`, `meal_participation`, `created_at`.
21. `households/{hid}/conversations/{convId}`: `type` (`HOUSE_GROUP`/`DIRECT`), `member_uids` (`array<string>`), `last_message_at`.
22. `households/{hid}/conversations/{convId}/messages/{msgId}`: `sender_uid`, `content`, `message_type`, `drive_file_id`, `ref_entity_id`, `read_by_uids`, `created_at`.
23. `households/{hid}/notifications/{notifId}`: `target_uid`, `event_type`, `title`, `body`, `is_read`, `idempotency_key`, `created_at`.
24. `households/{hid}/receipt_metadata/{receiptId}`: `uploaded_by_uid`, `drive_file_id`, `drive_folder` (`Receipts`), `mime_type`, `file_size_bytes`, `extraction_status`, `extracted_json`, `created_at`.
25. `households/{hid}/ai_conversations/{aiConvId}` & `ai_action_requests/{reqId}`: AI chat history and `PENDING`/`CONFIRMED`/`EXECUTED` action previews.
26. `households/{hid}/audit_logs/{logId}`: `actor_uid`, `actor_type`, `action`, `entity_type`, `entity_id`, `summary`, `created_at`.

### Private User Integration Tokens (Backend-Only, Denied to Client Rules)
- `user_oauth_tokens/{uid}`: Encrypted/server-only Google Drive OAuth 2.0 refresh/access tokens (`drive.file` scope).

---

## 3. Composite Indexes (`database/firestore.indexes.json`)
- `expenses`: `(status ASC, created_at DESC)`
- `settlements`: `(status ASC, created_at DESC)`
- `tasks`: `(status ASC, due_date ASC)`
- `notifications`: `(target_uid ASC, created_at DESC)`
- `messages`: `(created_at DESC)`
