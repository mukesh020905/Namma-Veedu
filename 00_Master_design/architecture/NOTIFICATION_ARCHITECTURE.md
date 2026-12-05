# NOTIFICATION ARCHITECTURE — NAMBA VEEDU

## 1. Omnichannel Delivery Design

NAMBA VEEDU supports 5 notification channels orchestrated by the backend:
1. **In-App Notifications** (stored in PostgreSQL, fetched/pushed via WebSocket & REST)
2. **Android Push** (Firebase Cloud Messaging — FCM)
3. **WhatsApp** (Official Meta WhatsApp Cloud API — opt-in, approved templates, webhook tracking)
4. **Telegram** (Official Telegram Bot API — linked accounts & supported groups)
5. **Email** (Optional SMTP/transactional provider)

> **Scheduling Independence:** Server-side reminders run via **Celery Beat** on the backend; they never depend on the Android app being open. Android `WorkManager` is used solely for local offline sync and token/preference reconciliation.

---

## 2. Notification Flow & Idempotency

```mermaid
flowchart LR
    Trigger["Domain Event or Celery Beat Cron"] --> CheckPref["Check User Preferences\n(Channel, Quiet Hours, Timezone)"]
    CheckPref --> Idem["Generate Idempotency Key\n(event_type + entity_id + user_id + bucket)"]
    Idem -->|Already Exists| Skip["Skip Duplicate"]
    Idem -->|New| Create["Insert notification + notification_deliveries (QUEUED)"]
    Create --> Queue["Dispatch to Celery Channel Workers"]
    Queue --> FCM["FCM Worker"]
    Queue --> WA["WhatsApp Cloud Worker"]
    Queue --> TG["Telegram Worker"]
    FCM & WA & TG -->|Retry with Exponential Backoff| Status["Update delivery_status\n(SENT / DELIVERED / FAILED)"]
```

---

## 3. Supported Notification Events (14 Events)

| Event Key | Trigger | Default Channels |
| :--- | :--- | :--- |
| `EXPENSE_CREATED` | New shared expense recorded | In-App, FCM |
| `EXPENSE_UPDATED` | Expense edited or reversed | In-App, FCM |
| `SETTLEMENT_REQUESTED` | Member initiates/requests settlement | In-App, FCM, WA/TG |
| `SETTLEMENT_CONFIRMED` | Recipient confirms payment | In-App, FCM |
| `RENT_DUE` | Scheduled reminder before rent due date | In-App, FCM, WA/TG |
| `UTILITY_BILL_DUE` | Electricity/Water/Wi-Fi/Gas bill due | In-App, FCM, WA/TG |
| `COOKING_REMINDER` | Daily reminder for assigned cook | In-App, FCM, WA/TG |
| `CLEANING_REMINDER` | Scheduled cleaning duty reminder | In-App, FCM |
| `GROCERY_LOW_STOCK` | Inventory falls below `min_threshold` | In-App, FCM |
| `FOOD_ATTENDANCE_REMINDER` | Reminder before meal cutoff time | In-App, FCM, WA/TG |
| `GUEST_ARRIVAL` | New guest registered for household | In-App, FCM |
| `MAINTENANCE_UPDATE` | Maintenance ticket status/assignee change | In-App, FCM |
| `NEW_CHAT_MESSAGE` | Offline recipient receives chat message | FCM |
| `MONTHLY_REPORT` | End-of-month expense summary ready | In-App, Email/PDF |

---

## 4. Quiet Hours, Timezones & Messaging Compliance

- **Timezone-Aware Scheduling:** User preferences store IANA timezone (e.g., `Asia/Kolkata`), custom reminder times, and `quiet_hours_start` / `quiet_hours_end`. Non-urgent notifications during quiet hours are deferred until quiet hours end.
- **WhatsApp Compliance:** Requires explicit `consent_given = true` in `messaging_account_links`, uses pre-approved Meta templates outside the 24-hour customer service window, verifies `X-Hub-Signature-256` on webhooks, and honors `STOP`/opt-out immediately. Individual messaging only unless official API supports groups.
- **Telegram Security:** Account linking uses a short-lived one-time verification code generated in-app; every incoming bot command validates `telegram_user_id -> user_id -> household_member` permissions.
