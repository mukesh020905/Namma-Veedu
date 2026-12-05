# SCREEN & NAVIGATION MAP — NAMBA VEEDU

## 1. Top-Level Navigation Graph

```mermaid
flowchart TD
    Splash["Splash Screen"] -->|Token Valid + Has House| MainTabs["Main 5-Tab Shell"]
    Splash -->|First Launch| Onboarding["Onboarding Carousel (3 Slides)"]
    Splash -->|Unauthenticated| Login["Login / Register"]
    Onboarding --> Login
    Login -->|Success, No House| HouseSetup["Create or Join House"]
    Login -->|Success, Has House| MainTabs
    HouseSetup --> MainTabs

    subgraph MainTabs["Bottom Navigation Bar"]
        Tab1["1. Veedu\n(Home Dashboard)"]
        Tab2["2. Money\n(Expenses, Splits, Bills, Settle)"]
        Tab3["3. AI\n(Veedu AI Chat, Voice, Recipes)"]
        Tab4["4. Squad\n(Members, Attendance, Tasks, Chat)"]
        Tab5["5. Me\n(Profile, Settings, Reports)"]
    end
```

---

## 2. Tab & Sub-Screen Inventory

| Tab | Primary Screen | Sub-Screens / Bottom Sheets |
| :--- | :--- | :--- |
| **1. Veedu** | `DashboardScreen` | Quick Add Expense Sheet, CameraX Receipt Scanner, Meal Attendance Quick Sheet, Notifications Inbox, House Switcher Sheet |
| **2. Money** | `MoneyHubScreen` | Add/Edit Expense, Split Configurator (5 modes), Expense Detail + Audit, Settlement & Simplify Debt, UPI Intent + Confirm Sheet, Rent & Utility Bills, Analytics & Reports Export |
| **3. AI** | `VeeduAiScreen` | Text/Voice Chat, Action Preview Confirmation Card, Receipt Extraction Review, AI Recipe Assistant |
| **4. Squad** | `SquadHubScreen` | House Group & 1:1 WebSocket Chat, Food & Meal Calendar, Shared Grocery List, Household Inventory, Tasks & Rotation, Maintenance Tickets, Guest Registry, Member Attendance |
| **5. Me** | `ProfileSettingsScreen` | Edit Profile, House Rules & Admin Settings, Invite Code / Approvals, Notification & Quiet Hours, WhatsApp & Telegram Linking, Language & Theme, Data Export & Delete Account |
