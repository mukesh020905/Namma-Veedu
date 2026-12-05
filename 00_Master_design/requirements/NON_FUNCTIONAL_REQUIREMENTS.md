# NON-FUNCTIONAL REQUIREMENTS — NAMBA VEEDU

| ID | Category | Requirement | Target / Metric |
| :--- | :--- | :--- | :--- |
| **NFR-001** | Performance | REST API p95 response time for standard CRUD endpoints | < 250 ms |
| **NFR-002** | Performance | Android cold start to interactive Dashboard/Splash | < 2.0 s |
| **NFR-003** | Performance | WebSocket chat message end-to-end delivery latency | < 300 ms |
| **NFR-004** | Reliability | Financial calculations precision | 100% exact (`Decimal` / integer paise; zero floats) |
| **NFR-005** | Reliability | Core household availability when AI service is down | 100% graceful degradation |
| **NFR-006** | Reliability | Idempotency for financial mutations, recurring bills, and notifications | Zero duplicate records under retries |
| **NFR-007** | Security | Password hashing | Argon2id (or bcrypt cost >= 12) |
| **NFR-008** | Security | Transport encryption | TLS 1.2+ (HTTPS / WSS) via Nginx |
| **NFR-009** | Security | Access & refresh token lifetimes | Access: 15-30 min; Refresh: 7-30 days with rotation & revocation |
| **NFR-010** | Security | Rate limiting | Per-IP and per-user throttling on auth, AI, and upload endpoints |
| **NFR-011** | Security | Prompt injection & AI tool safety | Strict Pydantic tool schemas; no raw SQL; RBAC re-verified at service layer |
| **NFR-012** | Usability | Accessibility contrast | WCAG 2.1 AA contrast ratio (>= 4.5:1 body, >= 3:1 large text) in Dark & Light themes |
| **NFR-013** | Usability | Touch targets & motion | >= 48dp touch targets; respect Android `reduce_motion` / Animator duration scale |
| **NFR-014** | Localization | Language & script support | English, Tamil (`Noto Sans Tamil`), and Tanglish; configurable playful UI copy |
| **NFR-015** | Maintainability | Architecture | Android MVVM + Repository; Backend Modular Monolith with clean layer boundaries |
| **NFR-016** | Portability | Containerized deployment | Docker & Docker Compose with environment-based configuration (`.env`) |
| **NFR-017** | Observability | Audit & logging | Immutable `audit_logs` for financial, membership, and AI write actions; structured JSON logs |
| **NFR-018** | Privacy | Location & guest data minimization | No continuous GPS tracking; minimal guest fields; user data export & account deletion |
