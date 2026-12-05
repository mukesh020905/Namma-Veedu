# PROJECT OVERVIEW — NAMBA VEEDU (நம்ப வீடு)

**Tagline:** *Our Home. Our Squad. Our Life.*  
**AI Assistant:** Veedu AI  
**Target Platform:** Native Android (Kotlin + Jetpack Compose) with Python FastAPI Modular Monolith Backend  

---

## 1. Executive Summary

**NAMBA VEEDU (நம்ப வீடு)** is an AI-powered, shared household management native Android application purpose-built for bachelors, college students, working professionals, and roommates living in shared rental accommodations.

Shared living often suffers from fragmented communication across WhatsApp groups, manual Excel/Splitwise tracking, forgotten utility bills, wasted food due to unknown meal attendance, unfair chore distribution, and awkward payment follow-ups. NAMBA VEEDU unifies **expenses, settlements, rent & utility bills, food attendance, groceries, inventory, chores, maintenance, guests, real-time house chat, and multilingual AI automation (English, Tamil, Tanglish)** into a single, squad-centric platform.

---

## 2. Target Audience

- **Bachelors & Working Professionals** sharing apartments or independent houses.
- **College & University Students** living in off-campus shared flats or PGs with shared kitchens.
- **Roommates & Co-living Squads** who split rent, groceries, cooking, and cleaning duties.

---

## 3. Core Value Propositions

| Pillar | Problem Solved | NAMBA VEEDU Solution |
| :--- | :--- | :--- |
| **Financial Clarity** | Forgotten splits, floating-point rounding errors, awkward reminders | Integer paise/Decimal precision, 5 split modes (including meal-attendance split), debt simplification, UPI intent + recipient confirmation |
| **Food & Kitchen Sync** | Cooking too much or too little, duplicate grocery runs | Meal attendance cutoff, cooking duty rotation, shared grocery list convertible to expense, low-stock inventory alerts |
| **Squad Accountability** | Unfair chore distribution, unacknowledged maintenance issues | Deterministic availability-aware task rotation, maintenance tickets with owner communication & expense linkage |
| **Multilingual Veedu AI** | Tedious form-filling, language barriers | Natural English, Tamil, and Tanglish text/voice commands via Hugging Face Inference Providers (`Qwen` LLM & `Whisper` ASR), CameraX receipt scanning (`Qwen2.5-VL`), recipe suggestions |
| **Omnichannel Alerts** | Missed dues or dinner cutoffs | FCM push notifications, real-time WebSocket chat, official Meta WhatsApp Cloud API & Telegram Bot two-way integration |

---

## 4. Mandatory Technology Stack

| Layer | Technologies |
| :--- | :--- |
| **Native Android** | Kotlin, Jetpack Compose, Material 3, MVVM + Repository Pattern, Hilt DI, Coroutines & StateFlow, Navigation Compose, Retrofit + OkHttp, Room (offline cache + sync queue), DataStore, WorkManager, CameraX, Firebase Cloud Messaging (FCM) |
| **Backend** | Python 3.x, FastAPI, SQLAlchemy, Pydantic, Alembic, PostgreSQL (source of truth), Redis, Celery + Celery Beat, WebSockets, JWT (Access + Refresh tokens) |
| **AI & ML** | Cloud-hosted via `huggingface_hub` (`InferenceClient`, `provider="auto"`): Qwen/Llama/Mistral LLMs, `openai/whisper-large-v3-turbo` (ASR), `Qwen/Qwen2.5-VL-7B-Instruct` (Vision); deterministic backend logic for all financial/scheduling math |
| **Integrations** | Meta WhatsApp Cloud API (official), Telegram Bot API, Firebase Cloud Messaging |
| **Testing** | Pytest, Pytest-BDD (Gherkin Given-When-Then), JUnit, Compose UI Testing, Android Instrumentation / UI Automator |
| **Deployment** | Docker, Docker Compose, Nginx (HTTPS reverse proxy), `.env` configuration |

---

## 5. High-Level System Context

```mermaid
flowchart LR
    Android["Native Android App\n(Kotlin + Compose + Room)"] -->|REST / WSS / HTTPS| Nginx["Nginx Reverse Proxy\n(TLS Termination)"]
    Nginx --> FastAPI["FastAPI Modular Monolith\n(API + WebSocket + AI Orchestrator)"]
    FastAPI --> PG["PostgreSQL\n(Source of Truth)"]
    FastAPI --> Redis["Redis\n(Cache, Pub/Sub, Broker)"]
    Celery["Celery + Beat Workers\n(Reminders, Bills, AI Async)"] --> Redis
    Celery --> PG
    FastAPI --> AI["Hugging Face Inference Providers\n(InferenceClient: LLM / Whisper / Vision)"]
    Celery --> FCM["Firebase Cloud Messaging"]
    Celery --> WA["Meta WhatsApp Cloud API"]
    Celery --> TG["Telegram Bot API"]
    WA -->|Webhooks| Nginx
    TG -->|Webhooks| Nginx
```

---

## 6. Design Philosophy & Brand Identity

- **Visual Tone:** Youthful, premium bachelor lifestyle (inspired by modern fintech, gaming squad UIs, and social apps). Explicitly avoids corporate ERP or generic banking aesthetics.
- **Default Theme:** Dark Mode (`#121212` background, `#1E1E24` cards, `#C6F135` lime primary accent, `#FF9F43` warm amber secondary accent). Full Light Mode (`#F7F8F2` background, `#557A00` primary accent) supported.
- **Typography:** Poppins (headings), Inter (body), Noto Sans Tamil (Tamil script fallback).
- **Bottom Navigation (5 Tabs):** `Veedu` (Home), `Money` (Expenses & Settlements), `AI` (Veedu AI), `Squad` (Members, Tasks & Chat), `Me` (Profile & Settings).
