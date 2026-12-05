# SYSTEM ARCHITECTURE — NAMBA VEEDU

## 1. Architectural Style: FastAPI Modular Monolith + Firebase Cloud Firestore + Google Drive + Native Android

NAMBA VEEDU uses **Firebase Authentication** and **Google Cloud Firestore** as the primary cloud database (no PostgreSQL server required), paired with **Python FastAPI** for sensitive business logic, atomic financial transactions, RBAC enforcement, and **Google Drive API v3** (`drive.file` scope) for optional user-authorized file & backup storage.

---

## 2. End-to-End Component Architecture

```mermaid
flowchart TB
    subgraph Client["Native Android App (Kotlin + Jetpack Compose)"]
        UI["Compose UI Screens\n(Material 3 Bachelor Theme)"]
        VM["ViewModels (StateFlow)"]
        Repo["Repositories\n(Firestore Listeners + REST Client)"]
        FBAuth["Firebase Auth SDK\n(Google Sign-In + Email/Password)"]
        FSLocal["Firestore Offline Persistence\n(+ Room PendingOps if needed)"]
        UI --> VM --> Repo
        Repo --> FBAuth
        Repo --> FSLocal
    end

    subgraph Firebase["Google Firebase"]
        Auth["Firebase Authentication\n(Identity Provider)"]
        FS["Cloud Firestore\n(Primary Cloud DB + Real-Time Sync + Rules)"]
        FCM["Firebase Cloud Messaging"]
    end

    subgraph Backend["FastAPI Modular Monolith"]
        API["REST Routers (/api/v1/*)"]
        Svc["Domain Services\n(Auth Verify, Households, Expenses, Settlements, AI)"]
        DriveSvc["Google Drive API v3 Client\n(User OAuth 2.0 drive.file)"]
        HF["Hugging Face InferenceClient\n(LLM, Whisper, Qwen-VL)"]
        API --> Svc
        Svc --> DriveSvc
        Svc --> HF
    end

    subgraph Drive["Google Drive (Optional User Storage)"]
        GDrive["NAMBA_VEEDU/\nReceipts, Reports, Photos, Backups"]
    end

    FBAuth <--> Auth
    FSLocal <-->|Snapshot Listeners & Rules| FS
    Repo -->|HTTPS + Firebase ID Token| API
    Svc -->|Firebase Admin SDK| FS
    Svc --> FCM
    DriveSvc -->|OAuth 2.0 Token| GDrive
```

---

## 3. Read vs. Write Responsibility Split

- **Direct Client Reads (Firestore Snapshot Listeners + Security Rules):** Household dashboard, member updates, grocery lists, task updates, chat messages, notifications, expense history — paginated & lifecycle-aware to optimize free-tier read quotas.
- **Backend-Controlled Writes (FastAPI + Firebase Admin SDK):** Expense creation/edits/reversals, split calculations (integer paise), debt settlements, household creation/joining/approvals, and Google Drive uploads. Android clients **cannot** bypass financial validation.
- **Offline Support:** Firestore Android offline persistence caches reads; financial mutations requiring atomic transactions must be confirmed online and never shown as completed while uncommitted.
