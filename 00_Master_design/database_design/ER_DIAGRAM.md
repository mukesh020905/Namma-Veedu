# ENTITY-RELATIONSHIP DIAGRAM — NAMBA VEEDU

## 1. Core Identity, Household & Financial ERD

```mermaid
erDiagram
    users ||--o{ household_members : joins
    households ||--o{ household_members : contains
    households ||--o| household_settings : configures
    households ||--o{ household_invitations : issues
    users ||--o{ refresh_tokens : owns

    households ||--o{ expenses : tracks
    expense_categories ||--o{ expenses : categorizes
    users ||--o{ expenses : pays
    expenses ||--|{ expense_splits : divided_into
    users ||--o{ expense_splits : owes
    receipt_documents ||--o| expenses : attached_to

    households ||--o{ settlements : records
    users ||--o{ settlements : pays_or_receives
    households ||--o{ recurring_bills : schedules
```

## 2. Food, Groceries, Inventory, Tasks & Maintenance ERD

```mermaid
erDiagram
    households ||--o{ member_attendance : logs
    users ||--o{ member_attendance : updates

    households ||--o{ meals : plans
    meals ||--o{ meal_attendance : tracks
    meals ||--o{ expenses : allocates_to

    households ||--o{ grocery_items : lists
    grocery_items ||--o| grocery_purchases : fulfilled_by
    expenses ||--o| grocery_purchases : linked_to

    households ||--o{ inventory_items : stocks
    inventory_items ||--o{ inventory_transactions : mutates

    households ||--o{ household_tasks : defines
    household_tasks ||--o{ task_assignments : rotates
    users ||--o{ task_assignments : assigned_to

    households ||--o{ maintenance_requests : logs
    households ||--o{ guests : hosts
```

## 3. Chat, Notifications, AI & Audit ERD

```mermaid
erDiagram
    households ||--o{ conversations : hosts
    conversations ||--o{ conversation_members : includes
    conversations ||--o{ messages : contains

    users ||--o{ notifications : receives
    notifications ||--o{ notification_deliveries : dispatches
    users ||--o| notification_preferences : sets
    users ||--o{ device_tokens : registers
    users ||--o{ messaging_account_links : links

    households ||--o{ ai_conversations : scopes
    ai_conversations ||--o{ ai_messages : stores
    ai_conversations ||--o{ ai_action_requests : proposes
    households ||--o{ audit_logs : audits
```
