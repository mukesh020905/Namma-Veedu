# SOFTWARE REQUIREMENTS SPECIFICATION (SRS) — NAMBA VEEDU

**Document ID:** SRS-NV-001  
**Version:** 1.0  
**Status:** Phase 0 Baseline  

---

## 1. Purpose & Scope

This Software Requirements Specification defines the complete functional, non-functional, interface, data, security, and operational requirements for **NAMBA VEEDU (நம்ப வீடு)** across its Native Android client, FastAPI backend, PostgreSQL database, Celery workers, AI orchestration layer, and external messaging channels.

---

## 2. System Actors & Roles

| Actor | Description | Privileges |
| :--- | :--- | :--- |
| **House Admin** | Creator of the household or promoted member | Full household settings, member approval/removal, role assignment, recurring bill configuration, expense audit review |
| **House Member** | Approved resident of a household | Expenses, settlements, attendance, meals, groceries, inventory, tasks, maintenance, guests, chat, Veedu AI, personal settings |
| **House Owner (External)** | Landlord/owner contacted for maintenance | No direct app login required; referenced in maintenance logs/communications |
| **Veedu AI** | Controlled AI Assistant actor | Executes read-only queries and prepares write action previews; **never** executes SQL directly or bypasses RBAC/confirmations |
| **System Scheduler** | Celery Beat background worker | Generates recurring bills, rotates tasks, dispatches scheduled reminders with idempotency |

---

## 3. Product Scope (25 Modules)

1. **Module 01:** Authentication & Session Management
2. **Module 02:** House Management & Multi-Household Isolation
3. **Module 03:** Dashboard & Quick Actions
4. **Module 04:** Expense Management & Multi-Mode Splitting
5. **Module 05:** Payment Settlement & Debt Simplification
6. **Module 06:** Rent & Utility Bills
7. **Module 07:** Member Attendance & Availability
8. **Module 08:** Food Management & Meal-Based Splitting
9. **Module 09:** Grocery Management
10. **Module 10:** Household Inventory
11. **Module 11:** Household Tasks & Deterministic Rotation
12. **Module 12:** Maintenance Management
13. **Module 13:** Guest Management
14. **Module 14:** Real-Time House Chat (WebSocket)
15. **Module 15:** Notification Management & Preferences
16. **Module 16:** Meta WhatsApp Cloud API Integration
17. **Module 17:** Telegram Bot API Integration
18. **Module 18:** Veedu AI Assistant (EN / TA / Tanglish)
19. **Module 19:** AI Model Integration (Hugging Face Inference Providers)
20. **Module 20:** AI Controlled Tool Execution
21. **Module 21:** AI Receipt Scanner (CameraX + Vision)
22. **Module 22:** AI Recipe Assistant
23. **Module 23:** Intelligent Analytics & Forecasting
24. **Module 24:** Reports (PDF / CSV Export & Share)
25. **Module 25:** User & App Settings

---

## 4. Operating Environment & Constraints

- **Android Client:** Native Kotlin + Jetpack Compose, minSdk 26 (Android 8.0+), targetSdk 35/36, Material 3, edge-to-edge layout.
- **Backend Server:** Python FastAPI running behind Nginx with HTTPS/WSS, backed by PostgreSQL 15+ and Redis 7+.
- **Financial Precision:** All monetary values MUST use `NUMERIC(12, 2)` / Python `Decimal` or integer **paise** (`BIGINT`). Floating-point (`float`/`double`) arithmetic is strictly prohibited for money.
- **Privacy Constraint:** Voluntary attendance only; **no** continuous GPS/location tracking.
- **AI Safety Constraint:** Core household features MUST remain 100% operational if the AI provider is offline. Unverified AI-extracted financial data MUST NOT be auto-saved.
- **Messaging Policy Constraint:** WhatsApp integration MUST use official Meta WhatsApp Cloud API with opt-in consent, approved templates, and webhook signature verification.

---

## 5. External Interfaces

1. **REST & WebSocket API:** `/api/v1/*` over HTTPS/WSS with JSON payloads and JWT Bearer authentication.
2. **Firebase Cloud Messaging (FCM):** Push notifications to registered Android device tokens.
3. **Meta WhatsApp Cloud API:** Outbound template/session messages and inbound webhook events.
4. **Telegram Bot API:** Bot commands, account linking tokens, and two-way Veedu AI interactions.
5. **AI Inference Services:** Backend-only integration with **Hugging Face Inference Providers** via the official `huggingface_hub` Python SDK (`InferenceClient`, `provider="auto"`). No local Ollama server, local GPU server, or local model downloads are required, and `HF_TOKEN` is never exposed to Android clients.
