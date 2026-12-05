# REQUIREMENT TRACEABILITY MATRIX (RTM) — NAMBA VEEDU

Maps Functional & Non-Functional Requirements (`FR`/`NFR`) to Acceptance Criteria (`AC`), Test Cases (`TC`), and Target Implementation Phase.

| Req ID | Module / Area | Acceptance Criteria | Test Case ID | Target Phase | Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `FR-001` – `FR-003` | Auth & Onboarding | `AC-001` | `TC-001` – `TC-004` | Phase 1, Phase 2 | Phase 2 Complete (Firebase ID Token + Android SDK Ready) |
| `FR-004` – `FR-006` | House & Isolation | `AC-002` | `TC-005` – `TC-008` | Phase 2 | Phase 2 Complete (Backend + Firestore Rules + Tests Verified) |
| `FR-007` – `FR-008` | Dashboard | — | `TC-009` – `TC-010` | Phase 1, Phase 2 | Phase 1 UI Complete (Demo Data Verified) |
| `FR-009` – `FR-011` | Expenses & Splits | `AC-003`, `AC-004`, `AC-005` | `TC-011` – `TC-016` | Phase 3 | Phase 3 Complete (Backend + Android + Tests Verified) |
| `FR-012` – `FR-013` | Settlements & UPI | `AC-006` | `TC-017` – `TC-020` | Phase 3 | Phase 3 Complete (Backend + Android + Tests Verified) |
| `FR-014` – `FR-015` | Rent & Utility Bills | `AC-011` | `TC-021` – `TC-023` | Phase 3 | Phase 3 Complete (Backend + Android + Tests Verified) |
| `FR-016` | Attendance | `AC-009` | `TC-024` – `TC-025` | Phase 4 | Phase 4 Complete (Backend + Android + Tests Verified) |
| `FR-017` – `FR-018` | Food & Meal Split | `AC-007` | `TC-026` – `TC-029` | Phase 4 | Phase 4 Complete (Backend + Android + Tests Verified) |
| `FR-019` – `FR-020` | Groceries | `AC-008` | `TC-030` – `TC-032` | Phase 4 | Phase 4 Complete (Backend + Android + Tests Verified) |
| `FR-021` | Inventory | — | `TC-033` – `TC-035` | Phase 4 | Phase 4 Complete (Backend + Android + Tests Verified) |
| `FR-022` | Household Tasks | `AC-009` | `TC-036` – `TC-038` | Phase 4 | Phase 4 Complete (Backend + Android + Tests Verified) |
| `FR-023` – `FR-024` | Maintenance & Guests | — | `TC-039` – `TC-041` | Phase 4 | Phase 4 Complete (Backend + Android + Tests Verified) |
| `FR-025` | Real-Time Chat | `AC-010` | `TC-042` – `TC-045` | Phase 5 | Phase 5 Complete (Backend WS + Android + Tests Verified) |
| `FR-026` – `FR-027` | Notifications & FCM | `AC-011` | `TC-046` – `TC-049` | Phase 5, Phase 6 | Phase 6 Complete (Prefs, Quiet Hours, Idempotency Verified) |
| `FR-028` – `FR-029` | WhatsApp & Telegram | `AC-012` | `TC-050` – `TC-053` | Phase 6 | Phase 6 Complete (Webhook HMAC, Opt-Out, Linking Verified w/ Mocks) |
| `FR-030` – `FR-034` | Veedu AI & Tools | `AC-013`, `AC-014` | `TC-054` – `TC-059` | Phase 7 | Phase 7 Complete (HF/Ollama, Guardrails, Confirm Gate Verified) |
| `FR-035` – `FR-036` | Receipt Scanner & Recipes | `AC-015` | `TC-060` – `TC-063` | Phase 8 | Phase 8 Complete (Whisper, Receipt Preview, Recipes Verified) |
| `FR-037` – `FR-040` | Analytics, Reports, Sync, Settings | — | `TC-064` – `TC-070` | Phase 9, Phase 10 | Phase 10 Complete (Regression + Docker + Release APK Verified) |
| `NFR-001` – `NFR-018` | Security, Precision, A11y, Docker | `AC-002`, `AC-004`, `AC-014` | `TC-071` – `TC-080` | Phase 1–10 | Phase 10 Complete (All Suites Passing) |
