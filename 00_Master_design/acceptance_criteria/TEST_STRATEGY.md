# TEST STRATEGY — NAMBA VEEDU

## 1. Testing Principles

- **Zero False Positives:** Never report a test as passing unless executed and verified in actual tool output.
- **BDD-First:** Every functional requirement and acceptance criterion is backed by Gherkin `.feature` files executed via **Pytest-BDD**.
- **Native Android Testing:** Use **JUnit 5/4**, **Compose UI Testing** (`createComposeRule`), and **Android Instrumentation / UI Automator**. Playwright is **not** used for native Android UI testing.
- **Financial & Security Rigor:** Dedicated property/boundary tests for integer paise arithmetic, split sums, household isolation (`403`), prompt injection, and idempotency.

---

## 2. Test Pyramid & Tooling

| Level | Scope | Framework / Tool | Location |
| :--- | :--- | :--- | :--- |
| **Unit Tests** | Domain logic, paise split math, debt simplification, rotation, ViewModels | `pytest`, `JUnit` | `backend/tests/unit/`, `android/app/src/test/` |
| **BDD Acceptance** | Gherkin Given-When-Then business & security scenarios | `pytest-bdd` | `100_Testing/features/`, `100_Testing/step_definitions/` |
| **API Integration** | FastAPI `TestClient` / `httpx` against Firebase Emulator Suite or in-memory Firestore test double | `pytest` | `100_Testing/api_tests/` |
| **Android UI Tests** | Compose screens, Dark/Light theme, navigation, accessibility | `Compose UI Test` | `android/app/src/androidTest/` |
| **Device E2E** | End-to-end flows on emulator/device | `UI Automator` | `100_Testing/android_tests/` |

---

## 3. External Integration Mocking Policy

When live credentials (Meta WhatsApp Cloud API, Telegram Bot Token, Firebase Admin SDK, or Hugging Face `HF_TOKEN`) are unavailable in CI/sandbox:
- External clients sit behind abstract interfaces (`WhatsAppClient`, `TelegramClient`, `FcmClient`, `AiProvider`).
- Unit/BDD tests verify payload formatting, webhook signature verification, and retry logic using deterministic mocks, and phase reports explicitly mark live external connectivity as **Unverified** until tested with real credentials.

---

## 4. Defect & Report Artifacts

Test runs generate structured summaries under `100_Testing/reports/` capturing:
- Executed command, pass/fail/skip counts
- Reproduction steps, expected vs. actual results, severity, and linked `FR-xxx` / `AC-xxx` IDs.
