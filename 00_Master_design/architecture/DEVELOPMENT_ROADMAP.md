# DEVELOPMENT ROADMAP — NAMBA VEEDU

## Phase-Gated Delivery Plan (Phases 0–10)

Each phase follows the strict gate: **Design Review -> Implementation -> Automated Tests -> Defect Fix -> Traceability Update -> Phase Completion Report -> User Approval**.

```mermaid
flowchart LR
    P0["Phase 0\nEnv & Master Design"] --> P1["Phase 1\nAndroid UI Shell & Theme"]
    P1 --> P2["Phase 2\nFirebase, Firestore & Drive"]
    P2 --> P3["Phase 3\nExpenses, Splits & Bills"]
    P3 --> P4["Phase 4\nFood, Grocery, Tasks, Maint"]
    P4 --> P5["Phase 5\nWS Chat & FCM Push"]
    P5 --> P6["Phase 6\nWhatsApp, Telegram & Sched"]
    P6 --> P7["Phase 7\nVeedu AI (HF Providers)"]
    P7 --> P8["Phase 8\nVoice, Receipt & Recipes"]
    P8 --> P9["Phase 9\nAnalytics, Reports, Sync"]
    P9 --> P10["Phase 10\nE2E, Docker, Release APK"]
```

| Phase | Scope | Exit Criteria |
| :--- | :--- | :--- |
| **Phase 0** | Workspace/env audit, 17 Master Design docs, ER/Architecture diagrams, Acceptance Criteria, RTM | All 17 docs complete; user approves Phase 0 |
| **Phase 1** | Native Android project, Bachelor Dark/Light Design System, Splash, Onboarding, Auth UI, 5-tab Bottom Nav, Dashboard UI (labeled demo data) | Complete — APK built, 4 unit + 3 Compose UI tests passed |
| **Phase 2** | FastAPI + Firebase Auth + Cloud Firestore + Security Rules + Household & Member management + Optional Google Drive API v3 (`drive.file`) | Auth, Household, Isolation, Firestore Rules, Concurrency & Drive tests pass |
| **Phase 3** | Expenses, 5 split modes (paise/Decimal), Settlements, UPI intent + confirmation, Rent & Utility bills | Financial precision & split sum tests pass; zero float math |
| **Phase 4** | Food attendance & meal-split, Availability calendar, Groceries -> Expense, Inventory, Tasks rotation, Guests, Maintenance | All Phase 4 Pytest-BDD & Compose UI tests pass |
| **Phase 5** | WebSocket House Chat (group + 1:1), read/delivery status, FCM push notifications | Real-time WS tests & FCM token registration verified |
| **Phase 6** | Meta WhatsApp Cloud API, Telegram Bot API, Celery Beat notification scheduler, preferences, delivery tracking | Webhook signature, idempotency, and mocked/live channel tests pass |
| **Phase 7** | Hugging Face Inference Providers (`huggingface_hub`), Veedu AI chat (EN/TA/Tanglish), 17 controlled tools, cost controls, confirmation gate | Prompt injection, RBAC, quota, and confirmation-gate tests pass |
| **Phase 8** | HF Whisper ASR voice input, CameraX receipt scanner + `Qwen2.5-VL` extraction, AI recipe assistant | Receipt validation & allergy-safe recipe tests pass |
| **Phase 9** | Analytics, statistical demand forecasting, PDF/CSV reports, Room offline sync queue improvements | Report export & offline conflict resolution tests pass |
| **Phase 10** | Full regression/security/performance suite, Docker Compose + Nginx HTTPS prod stack, Release APK, user docs | All tests green, Docker stack healthy, signed/release APK built |
