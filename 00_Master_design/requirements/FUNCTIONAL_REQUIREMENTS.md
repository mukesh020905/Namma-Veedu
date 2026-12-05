# FUNCTIONAL REQUIREMENTS — NAMBA VEEDU

Every functional requirement is assigned a unique ID (`FR-001` through `FR-050`) mapped to its module, priority, and acceptance criteria.

---

## Module 01: Authentication
- **FR-001 (P0):** System shall provide user registration with email/phone, display name, and securely hashed password (Argon2id/bcrypt); plaintext passwords shall never be stored.
- **FR-002 (P0):** System shall support login, JWT access + refresh token issuance, automatic token refresh, password reset flow, and secure logout with refresh token revocation.
- **FR-003 (P0):** Android client shall display Splash and Onboarding screens, and persist tokens securely using EncryptedSharedPreferences / Android Keystore-backed DataStore.

## Module 02: House Management
- **FR-004 (P0):** Users shall be able to create a household (name, optional address, profile image) or join via an invitation code subject to admin approval.
- **FR-005 (P0):** System shall support multiple households per user with an active household switcher, Admin/Member RBAC, member removal, house rules, and household settings.
- **FR-006 (P0):** Backend shall enforce strict household-level data isolation and verify active membership on every protected endpoint.

## Module 03: Dashboard
- **FR-007 (P0):** Dashboard (`Veedu` tab) shall display live monthly household/individual expenses, payable/receivable balances, members at home, meal attendance, today's cooking & cleaning duties, pending tasks, low-stock groceries, upcoming bills, recent expenses/messages, and AI insights.
- **FR-008 (P0):** Dashboard shall provide quick actions for Add Expense, Scan Receipt, Update Food Attendance, Add Grocery, Complete Task, and Open Veedu AI.

## Module 04: Expense Management
- **FR-009 (P0):** Users shall create, edit, and soft-delete/reverse expenses with full audit history across 12 predefined categories (Rent, Groceries, Food, Electricity, Water, Wi-Fi, Gas, Maintenance, Cleaning, Household purchases, Entertainment, Other).
- **FR-010 (P0):** System shall support 5 split modes: Equal, Custom Amount, Percentage, Share-based, and Meal Attendance-based, validating that split sum equals total expense in integer paise / `Decimal`.
- **FR-011 (P1):** Users shall attach receipt images, add notes, and search/filter/summarize expense history by month, category, or member.

## Module 05: Payment Settlement
- **FR-012 (P0):** System shall compute member-wise outstanding balances, net payable/receivable, and debt simplification graph.
- **FR-013 (P0):** System shall support partial and full settlements, UPI payment intent launch, payment reference recording, explicit recipient confirmation, and disputed payment handling. Launching a UPI app shall NOT auto-mark a settlement as paid.

## Module 06: Rent and Utility Bills
- **FR-014 (P1):** Admins shall configure monthly rent and recurring utility bills (Electricity, Water, Wi-Fi, Gas) with custom split rules, due dates, payment status, and historical records.
- **FR-015 (P1):** Scheduled bill generation shall be idempotent to prevent duplicate recurring bills.

## Module 07: Attendance Management
- **FR-016 (P1):** Members shall voluntarily update daily availability status (`AT_HOME`, `AWAY`, `TRAVELLING`), expected return date, and notes on a calendar view without continuous location tracking.

## Module 08: Food Management
- **FR-017 (P0):** Members shall mark Breakfast, Lunch, and Dinner attendance (including guest meals) before configured meal cutoff times, and view/assign cooking duties.
- **FR-018 (P0):** Attendance-based expense splitting shall allocate meal-linked expenses strictly among participating members (e.g., Rs. 600 / 3 participating = Rs. 200 each; non-participating = Rs. 0) and allow authorized review/confirmation.

## Module 09: Grocery Management
- **FR-019 (P1):** Members shall manage a shared grocery shopping list with category, quantity, unit, estimated/actual price, priority, purchaser, and status.
- **FR-020 (P1):** Purchased grocery items shall be convertible into a shared expense (with optional receipt) with idempotency checks preventing duplicate expense creation.

## Module 10: Household Inventory
- **FR-021 (P1):** System shall track household stock items (rice, oil, milk, vegetables, eggs, spices, gas cylinder, cleaning supplies, toiletries, custom) with unit consistency, stock addition/consumption, minimum thresholds, low-stock alerts, expiry dates, and stock history.

## Module 11: Household Tasks
- **FR-022 (P1):** System shall manage cooking, cleaning, dishwashing, garbage disposal, grocery runs, and custom recurring tasks with deterministic availability-aware duty rotation, reassignment, completion, and overdue tracking.

## Module 12: Maintenance Management
- **FR-023 (P2):** Members shall log maintenance complaints (plumbing, electrical, appliance, internet) with photos, priority, assignee, status (`OPEN`, `IN_PROGRESS`, `RESOLVED`), house owner communication notes, and optional expense linkage.

## Module 13: Guest Management
- **FR-024 (P2):** Members shall register guests (name, invited-by, arrival/departure dates, meal participation, optional guest expenses) and trigger guest arrival notifications.

## Module 14: House Chat
- **FR-025 (P0):** System shall provide real-time household group chat and 1:1 member chat over WebSocket with text, image attachments, expense/task references, delivery/read receipts, unread counts, pagination, and reconnection handling.

## Module 15: Notification Management
- **FR-026 (P1):** System shall deliver notifications across In-App, FCM Push, WhatsApp, Telegram, and optional Email for 14 household event types.
- **FR-027 (P1):** Users shall configure per-channel preferences, quiet hours, custom reminder times, and timezone-aware schedules; backend shall enforce idempotency keys, retries, and delivery status tracking.

## Module 16: WhatsApp Integration
- **FR-028 (P2):** System shall integrate with official Meta WhatsApp Cloud API supporting opt-in registration, approved templates, webhook signature verification, delivery webhooks, opt-out handling, and two-way Veedu AI interactions.

## Module 17: Telegram Integration
- **FR-029 (P2):** System shall provide a Telegram Bot with secure account linking, household/individual/group notifications, and permission-verified commands for expenses, attendance, tasks, balances, and Veedu AI.

## Module 18: Veedu AI Assistant
- **FR-030 (P1):** Veedu AI shall support English, Tamil, and Tanglish via text and voice input (with optional voice output), maintaining conversation history, suggested prompts, and structured action previews.
- **FR-031 (P1):** Veedu AI shall never execute raw SQL, fabricate records, or bypass authorization; sensitive/write actions shall require explicit user confirmation.

## Module 19: AI Model Integration
- **FR-032 (P1):** Backend shall implement a modular AI provider interface with **Hugging Face Inference Providers** (`huggingface_hub.InferenceClient`, `provider="auto"`) as the primary inference mechanism, configurable via `.env` without Android app changes, with strict per-user/household daily limits, token caps, caching, and retry backoff.
- **FR-033 (P1):** System shall gracefully degrade when AI services are unavailable so all core household workflows continue functioning.

## Module 20: AI Tool Execution
- **FR-034 (P1):** Backend shall expose a controlled Pydantic-validated tool registry (8 read-only tools + 9 write/prepare tools) with 14-step execution workflow, confirmation gates, and audit logging.

## Module 21: AI Receipt Scanner
- **FR-035 (P1):** Android CameraX scanner shall capture/select receipt images, validate file type/size, upload securely, extract merchant/date/line items/tax/total/category via vision model, and present an editable confirmation screen before saving.

## Module 22: AI Recipe Assistant
- **FR-036 (P2):** Recipe assistant shall suggest meals using actual household inventory, member count, preferences, cooking time, budget, and declared food allergies without inventing stock quantities.

## Module 23: Intelligent Analytics
- **FR-037 (P2):** System shall provide monthly, category-wise, member-wise, food, grocery, utility, and task analytics using historical records, with simple statistical forecasting initially and optional `chronos-bolt-small` labeled as estimates.

## Module 24: Reports
- **FR-038 (P2):** System shall generate 7 report types (Monthly Household, Individual Expense, Settlement, Grocery, Food, Task, Utility Bill) exportable as PDF and CSV with Android share sheet and optional scheduled delivery.

## Module 25: Settings
- **FR-039 (P1):** Users shall manage profile, avatar, house settings, language (EN/TA/Tanglish), theme (Dark/Light/System), notification/AI preferences, WhatsApp/Telegram linking, privacy, data export, account deletion, and logout.

## Offline Synchronization (Cross-Cutting)
- **FR-040 (P1):** Android client shall cache household data in Room and queue offline mutations using idempotency keys, version-based conflict detection, retry policies via WorkManager, and explicit sync status indicators.
