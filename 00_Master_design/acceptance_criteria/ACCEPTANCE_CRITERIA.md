# ACCEPTANCE CRITERIA (GHERKIN) — NAMBA VEEDU

All scenarios follow Behavior-Driven Development (Given-When-Then) and are mapped to `AC-xxx` IDs.

---

### AC-001: Firebase Authentication & Session Sync (Positive)
```gherkin
Feature: Firebase Authentication & Session Management
  Scenario: User signs in with Firebase and syncs session with FastAPI
    Given a user authenticates via Firebase Authentication (Email/Password or Google Sign-In)
    When the Android client sends POST /api/v1/auth/session with a valid Firebase ID token
    Then FastAPI verifies the Firebase ID token via Firebase Admin SDK
    And upserts the user profile in Firestore users/{uid} without storing any password
    And returns the user's profile and active household metadata.
```

### AC-016: Google Drive OAuth & Private Upload (Positive / Security)
```gherkin
Feature: Google Drive Integration
  Scenario: User links Google Drive with drive.file scope and uploads receipt
    Given an authenticated member links their Google account via OAuth 2.0 drive.file scope
    When the member uploads a validated receipt image
    Then FastAPI creates NAMBA_VEEDU/Receipts if missing
    And uploads the file privately without public permissions
    And stores the Drive file ID and metadata in Firestore receipt_metadata.
```

### AC-002: Household Isolation (Security / Negative)
```gherkin
Feature: Household Isolation
  Scenario: Cross-household expense access is blocked
    Given a user belongs to Household A
    And an expense belongs to Household B
    When the user requests the expense from Household B
    Then the backend rejects unauthorized access with HTTP 403
    And no Household B information is returned.
```

### AC-003: Equal Expense Splitting & Precision (Positive)
```gherkin
Feature: Expense Splitting
  Scenario: Equal expense splitting across 4 members
    Given a household has four active members
    And one member paid Rs. 800 for groceries
    When the member selects equal splitting
    And confirms the expense
    Then each member's expense share is Rs. 200
    And the payer's net receivable is Rs. 600
    And each other member owes Rs. 200
    And the expense is recorded only once.
```

### AC-004: Split Validation Boundary (Negative / Boundary)
```gherkin
  Scenario: Custom split mismatch is rejected
    Given an expense total is Rs. 500.00
    When the member submits custom splits summing to Rs. 499.00
    Then the backend rejects the request with HTTP 422
    And no expense or split rows are created.
```

### AC-005: Idempotent Expense Creation (Concurrency)
```gherkin
  Scenario: Duplicate retry with same idempotency key
    Given a client sends POST /api/v1/expenses with X-Idempotency-Key "key-123"
    When the same request is retried due to network timeout
    Then the backend returns the original expense without creating a duplicate.
```

### AC-006: UPI Settlement Confirmation Rule (Negative / Positive)
```gherkin
Feature: Payment Settlement
  Scenario: Launching UPI app does not auto-confirm settlement
    Given Member A owes Member B Rs. 500
    When Member A launches the UPI payment intent from the app
    Then the settlement status remains PENDING_CONFIRMATION
    And balances do not change until Member B explicitly confirms receipt.
```

### AC-007: Meal Attendance-Based Splitting (Positive)
```gherkin
Feature: Food Management
  Scenario: Dinner expense split only among participating members
    Given a household has 4 active members
    And 3 members marked attending for Dinner
    And 1 member marked not attending before cutoff
    When a Dinner expense of Rs. 600 is allocated by meal attendance
    Then each participating member owes Rs. 200
    And the non-participating member owes Rs. 0.
```

### AC-008: Grocery to Expense No-Duplicate Guard (Negative)
```gherkin
Feature: Grocery Management
  Scenario: Converting purchased grocery item to expense twice
    Given a grocery item was already converted into an expense
    When a member attempts to convert the same purchase into an expense again
    Then the backend rejects duplicate expense creation.
```

### AC-009: Deterministic Task Rotation with Availability (Positive)
```gherkin
Feature: Household Tasks
  Scenario: Away member is skipped in cooking duty rotation
    Given Member C is marked AWAY for today
    When the daily cooking duty rotation runs
    Then Member C is skipped
    And the next AT_HOME member in rotation_order is assigned.
```

### AC-010: Real-Time WebSocket Chat Authorization (Security)
```gherkin
Feature: House Chat
  Scenario: Non-member cannot connect to household WebSocket room
    Given a user is not a member of Household A
    When the user attempts to open WS /ws/chat/{household_a_id}
    Then the connection is rejected with close code 4403.
```

### AC-011: Notification Delivery & Duplicate Prevention (Positive / Concurrency)
```gherkin
Feature: Notification Delivery
  Scenario: Rent reminder queued once and delivered
    Given a rent payment is pending
    And a member has enabled rent reminders
    When the configured reminder time is reached
    Then the notification is queued
    And sent through the selected channel
    And the delivery result is recorded
    And duplicate reminders are prevented via idempotency key.
```

### AC-012: WhatsApp Two-Way AI Attendance Update (Positive)
```gherkin
Feature: WhatsApp Integration
  Scenario: Tanglish dinner opt-out over WhatsApp
    Given a member has linked and consented to WhatsApp
    When the member sends "Inniku dinner ku naan vara maten."
    And the Meta webhook signature is valid
    Then Veedu AI identifies the linked member
    And prepares an attendance update for Dinner
    And confirms the update back to the member.
```

### AC-013: AI Financial Confirmation Gate (Safety)
```gherkin
Feature: Veedu AI Assistant
  Scenario: AI expense command requires explicit confirmation
    Given a member requests "Groceries ku 500 rupees spend pannen" using Veedu AI
    When the AI extracts the amount and participants
    Then the application displays an action preview
    And no financial record is created
    Until the member explicitly confirms the action.
```

### AC-014: AI Service Outage & Quota Graceful Fallback (Failure)
```gherkin
  Scenario: Core app works when Hugging Face Inference Providers are unavailable
    Given Hugging Face Inference Providers are unreachable or AI_ENABLED is false
    When a member creates a manual expense in the Android app
    Then the expense is saved normally
    And the AI tab displays a clear temporary unavailability notice without fake AI responses.

  Scenario: Daily AI request limit is enforced
    Given a household or user has reached AI_DAILY_REQUEST_LIMIT
    When the member sends another Veedu AI request
    Then the backend rejects the request with HTTP 429 and a clear limit message
    And no external Hugging Face API call is made.
```

### AC-015: Receipt Scanner Verification Gate (Safety / Negative)
```gherkin
Feature: AI Receipt Scanner
  Scenario: Unverified or inconsistent receipt is not auto-saved
    Given a user scans a blurred receipt where line items do not sum to total
    When the vision model returns extraction warnings
    Then the Android app displays an editable preview with warnings
    And no expense is saved until the user corrects and confirms.
```
