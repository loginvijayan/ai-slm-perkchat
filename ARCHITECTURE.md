<div align="center">

# 🏛️ PerkChat — System Architecture

### A Complete Technical & Visual Reference for All Audiences

</div>

---

## 🗺️ The Big Picture — For Everyone

Before diving into any technical detail, here is the simplest way to understand what PerkChat does:

> **Think of PerkChat as a well-prepared HR expert** who has read every company policy document, knows every employee's personal data (leave, salary, benefits), and is available 24/7 to answer any question — instantly and accurately.
>
> The difference from a human HR expert: PerkChat **never forgets, never leaves data in the cloud, and costs nothing per conversation.**

The system is made up of **four building blocks**:

| Building Block | Plain English | Technical Role |
| :--- | :--- | :--- |
| 🪟 **Widget** | The chat bubble on your portal | Frontend UI embedded in any web page |
| 🏗️ **Chat Backend** | The brain that understands and responds | Spring Boot API, Hybrid RAG orchestrator |
| 🗄️ **Databases** | Where company and employee data lives | PostgreSQL (structured) + ChromaDB (AI vectors) |
| 🤖 **PerkLM** | The AI that generates human-like answers | Custom-trained Llama 3.2 1B, runs locally |

---

## 📐 Architecture Overview Diagram

![PerkChat System Architecture](../docs/perkchat_architecture.png)

The diagram above shows the five layers of PerkChat from the employee (top) down to the AI model (bottom). Here's what each layer does:

```
┌─────────────────────────────────────────────────────────────────────┐
│  L1 · EXPERIENCE   Employees & HR Portals (Browser / Mobile)        │
│                    Any web portal — just add a <script> tag          │
└──────────────────────────────┬──────────────────────────────────────┘
                               │ HTTPS
┌──────────────────────────────▼──────────────────────────────────────┐
│  L2 · INTERFACE    PerkChat Widget (Vanilla JS + CSS)                │
│                    Zero-dependency chat bubble · JWT auth · ARIA     │
└───────────────┬──────────────────────────────────────┬──────────────┘
                │ REST via Bearer JWT                   │ REST x-admin-token
┌───────────────▼───────────────┐     ┌────────────────▼──────────────┐
│  L3a · CHAT BACKEND           │     │  L3b · ADMIN API              │
│  Spring Boot 3.4 · Port 8080  │     │  Node.js · Port 3000          │
│  • JWT Auth                   │     │  • Tenant Provisioning        │
│  • Hybrid RAG Orchestration   │     │  • API Key Generation         │
│  • Document Ingestion         │     │  • Storage Directory Setup    │
│  • Audit Logging              │     │  • Tenant Lifecycle Mgmt      │
└──────┬──────┬──────────┬──────┘     └───────────────┬───────────────┘
       │      │          │                             │
┌──────▼──┐ ┌─▼───────┐ ┌▼────────────┐ ┌────────────▼──────────────┐
│L4a      │ │L4b      │ │L4c          │ │L4d                        │
│Postgres │ │ChromaDB │ │File Storage │ │PostgreSQL (tenants table) │
│:5432    │ │:8000    │ │(local FS)   │ │(shared with L4a)          │
│Structured│ │Vectors  │ │PDF/DOCX etc │ └───────────────────────────┘
│employee │ │+ tenant │ │waiting for  │
│data     │ │metadata │ │ingestion    │
└─────────┘ └─────────┘ └──────┬──────┘
                                │ auto-watched
┌───────────────────────────────▼───────────────────────────────────┐
│  L5 · AI ENGINE    Ollama (:11434)                                │
│                    • PerkLM  (1B, LoRA fine-tuned, GGUF Q4_K_M)  │
│                    • nomic-embed-text  (embedding model)          │
└───────────────────────────────────────────────────────────────────┘
```

---

## 🔄 The Three Core Workflows

### Workflow 1 — Onboarding a New Company (Admin Flow)

*Who does this*: An IT admin or operator, once per new client organization.

```mermaid
flowchart LR
    A["👤 HR Admin\n(Operator)"] -->|"POST /admin/onboard\n{name, welcome_message}"| B["⚙️ Admin API\nNode.js :3000"]
    B -->|"INSERT INTO\nchatbot.tenants"| C[("🗄️ PostgreSQL")]
    B -->|"mkdir storage/\ntenants/{uuid}/"| D["📁 File System"]
    B -->|"Returns:\ntenant_id\napi_key\ndirectory_path"| A
    A -->|"Copies HR PDFs\nPolicy docs\nBenefit guides"| D
    D -->|"Spring Integration\npolls every 10s"| E["🧠 Chat Backend\nIngestion Pipeline"]
    E -->|"Tika parse\n→ Chunk 800 tokens\n→ Embed"| F[("🔵 ChromaDB\nVector Store")]
```

**Plain English**: The admin provides the company name, gets back a folder path and an API key. Drop PDF documents into that folder — they're automatically read, understood, and stored as searchable AI knowledge within seconds.

---

### Workflow 2 — Document Ingestion (Automatic / Background)

*Who triggers this*: Nobody — it's fully automatic the moment a file lands in the tenant directory.

```mermaid
flowchart TD
    A["📄 New File Arrives\ne.g. EmployeeBenefits.pdf"] --> B["🔍 RecursiveDirectoryScanner\nSpring Integration · polls every 10s"]
    B --> C{"Already\nprocessed?\nSHA-256 check"}
    C -->|"Yes → skip"| Z["✅ Done (idempotent)"]
    C -->|"No → process"| D["📑 Apache Tika\nParse: PDF/DOCX/XLSX/TXT/HTML"]
    D --> E["✂️ TokenTextSplitter\n800 tokens / chunk\n100-token overlap"]
    E --> F["🏷️ Metadata Enrichment\n+tenant_id +source +ingested_at"]
    F --> G["🤖 nomic-embed-text\nOllama :11434\nGenerate embeddings"]
    G --> H[("🔵 ChromaDB :8000\nStore vectors\nwith tenant_id filter")]
    H --> I["📋 ingestion_log\nMark as processed\nStore SHA-256"]
```

**Plain English**: Think of this as an automatic librarian — the moment you drop a document in the folder, the librarian reads it, understands what it's about, and files it in a way that the AI can find the right passage instantly when an employee asks a related question.

**Key design decisions explained:**
- **SHA-256 checksum**: Prevents duplicate processing if the same file is copied twice.
- **800-token chunks with 100-token overlap**: Large enough to preserve meaning, small enough for fast retrieval. Overlap ensures no context is lost at chunk boundaries.
- **`tenant_id` on every chunk**: Ensures an employee from Company A can never accidentally retrieve a policy from Company B.

---

### Workflow 3 — Employee Chat (Real-Time, Per Query)

*Who does this*: Every employee, every time they ask a question.

```mermaid
sequenceDiagram
    participant W as 💬 PerkChat Widget
    participant C as 🧠 Chat Backend<br/>Spring Boot :8080
    participant P as 🗄️ PostgreSQL
    participant V as 🔵 ChromaDB
    participant L as 🤖 PerkLM<br/>Ollama :11434

    Note over W,C: Step 1 — Authentication (first open only)
    W->>C: POST /api/v1/auth/token<br/>{apiKey, userId}
    C->>P: SELECT * FROM tenants WHERE api_key = ?
    P-->>C: Tenant record (tenant_id, welcome_message)
    C-->>W: JWT (24h, tenant_id + user_id embedded)

    Note over W,L: Step 2 — Chat (every message)
    W->>C: POST /api/v1/chat<br/>Authorization: Bearer JWT<br/>{message: "What is my leave balance?"}
    
    C->>C: Extract tenant_id + user_id from JWT
    C->>C: Intent Detection<br/>→ Detected: LEAVE_BALANCE
    
    C->>P: SELECT * FROM timeoff_balances<br/>WHERE user_id=? AND tenant_id=?
    P-->>C: {Annual: 12 remaining, Sick: 8 remaining}
    
    C->>V: similarity_search(<br/>  query="leave balance",<br/>  topK=5,<br/>  filter={tenant_id: "uuid"}<br/>)
    V-->>C: 5 relevant policy document chunks

    C->>C: Build Hybrid Prompt<br/>[Live Data] + [Policy Docs] + [Guardrails]
    
    C->>L: POST /api/generate<br/>{model: "perklm", prompt: hybridPrompt,<br/>temperature: 0.3}
    L-->>C: "Based on your records, you have<br/>12 days Annual Leave remaining..."<br/>+ 3 follow-up suggestions

    C->>P: INSERT INTO conversations<br/>{message, response, hmac_hash, metadata}
    C-->>W: {response, intent: "LEAVE_BALANCE", latencyMs: 1842}
```

**Plain English — the 5 stages of a single question:**

1. **🔐 Verify identity** — "Who is this employee and which company are they from?"
2. **🎯 Understand intent** — "What kind of question is this? (leave, salary, benefits, PF?)"
3. **📊 Get live data** — "Look up this employee's actual numbers from the database."
4. **📚 Find relevant policy** — "Find the 5 most relevant policy document passages for this question."
5. **🤖 Generate human answer** — "Combine the data + policy + instructions into a prompt, ask PerkLM to write a professional response."

---

## 🗄️ Data Architecture

### PostgreSQL Schema — `chatbot`

```
chatbot (PostgreSQL schema)
│
├── tenants                    — One row per organization
│   ├── id (UUID PK)
│   ├── name
│   ├── api_key (indexed, unique)
│   ├── welcome_message
│   ├── directory_path
│   └── created_at
│
├── conversations              — Full audit trail (HMAC hash-chained)
│   ├── id, tenant_id (FK), session_id, user_id
│   ├── message, response
│   ├── metadata (JSONB: intent, latency_ms, model)
│   ├── audit_hash (SHA-256 HMAC chain)
│   └── timestamp
│
├── employee_profiles          — Who works where
│   ├── user_id + tenant_id (PK)
│   ├── department, designation, joining_date
│   ├── reporting_manager_id, insurance_id, email, status
│
├── benefits_plans_eligibility — Grade-based benefit plans
│   ├── tenant_id, plan_name, grade_level
│   ├── min_tenure_months
│   └── coverage_details (JSONB — flexible benefit details)
│
├── payroll_summaries          — Salary records
│   ├── tenant_id, user_id, last_pay_date
│   └── gross_salary, net_pay, tax_declarations_link
│
├── timeoff_balances           — Real-time leave tracker
│   ├── tenant_id, user_id, leave_type (Annual/Sick/Maternity/...)
│   ├── total_entitled, consumed
│   └── remaining (GENERATED ALWAYS AS total_entitled - consumed)
│
├── benefits_allowance_paid    — Gym, Internet, Meal etc.
│   ├── tenant_id, user_id, allowance_type
│   ├── amount, payout_cycle, last_processed_date
│
├── pf_information             — Provident Fund tracker
│   ├── tenant_id, user_id, uan_number
│   ├── employee_contribution, employer_contribution, vpf_contribution
│   ├── total_balance (GENERATED ALWAYS — auto-computed)
│   └── nominee_name
│
└── ingestion_log              — Idempotency tracker for file ingestion
    ├── tenant_id, file_path, file_hash (SHA-256)
    ├── status (processed / failed / skipped)
    └── processed_at, error_message
```

### ChromaDB — Vector Store

```
ChromaDB Collection: perkchat_default
│
└── Document (per chunk)
    ├── id          — Auto UUID
    ├── embedding   — 768-dim float vector (nomic-embed-text)
    ├── document    — The text chunk (800 tokens)
    └── metadata
        ├── tenant_id   — UUID for strict tenant isolation
        ├── source      — Original filename (e.g. "EmployeeBenefits.pdf")
        └── ingested_at — ISO 8601 timestamp
```

Every ChromaDB query **always includes** `filter={tenant_id: "uuid"}` — making cross-tenant data leakage architecturally impossible, even if the vector distances happen to be similar.

---

## 🔐 Security Architecture

```
┌────────────────────────────────────────────────────────────────┐
│  TRUST BOUNDARY: Everything runs inside your infrastructure    │
│                                                                │
│  ┌─────────────────┐    ┌──────────────────────────────────┐  │
│  │  Admin API      │    │  Chat Backend                    │  │
│  │                 │    │                                  │  │
│  │  x-admin-token  │    │  JWT (HS384, 24h expiry)         │  │
│  │  (shared secret)│    │  → tenant_id scoped              │  │
│  │                 │    │  → user_id embedded              │  │
│  │  Rate-limited   │    │                                  │  │
│  │  via             │    │  CORS: explicit origin whitelist │  │
│  │  express-rate-  │    │  (localhost:3001, your portal)   │  │
│  │  limit          │    │                                  │  │
│  └─────────────────┘    │  Audit: HMAC-SHA256 hash chain   │  │
│                         │  Every turn links to previous    │  │
│                         │  (tamper-evident log)            │  │
│                         └──────────────────────────────────┘  │
│                                                                │
│  PerkLM runs via Ollama (localhost:11434)                      │
│  → No data sent to OpenAI / Google / any external API          │
│  → GDPR-compliant by architecture                              │
└────────────────────────────────────────────────────────────────┘
```

---

## 🧠 AI Architecture — The Hybrid RAG Design

The key innovation in PerkChat is **Hybrid RAG** — combining two retrieval methods for a single answer:

```
                  Employee Question
                        │
                        ▼
             ┌─────────────────────┐
             │   Intent Detection  │
             │ (Rule-based + NLP)  │
             └──────────┬──────────┘
                        │
           ┌────────────┴────────────┐
           │                         │
           ▼                         ▼
  ┌─────────────────┐     ┌─────────────────────┐
  │  STRUCTURED     │     │  SEMANTIC (Vector)   │
  │  RETRIEVAL      │     │  RETRIEVAL           │
  │                 │     │                      │
  │  PostgreSQL SQL │     │  ChromaDB search     │
  │  (for live data)│     │  (for policy docs)   │
  │                 │     │                      │
  │  "12 days       │     │  Top-5 relevant      │
  │  Annual leave   │     │  chunks from         │
  │  remaining"     │     │  HR documents        │
  └────────┬────────┘     └──────────┬───────────┘
           │                         │
           └────────────┬────────────┘
                        │
                        ▼
          ┌─────────────────────────┐
          │  Hybrid Prompt Builder  │
          │                         │
          │  [Identity + Persona]   │
          │  [Policy Doc Context]   │
          │  [Live Employee Data]   │
          │  [Behavioral guardrails]│
          └──────────┬──────────────┘
                     │
                     ▼
          ┌─────────────────────┐
          │  PerkLM (via Ollama)│
          │  Temperature: 0.3   │ ← Lower = more factual
          │  Context: 8192 tok  │
          └──────────┬──────────┘
                     │
                     ▼
          ┌─────────────────────┐
          │  Structured Response│
          │  • Main answer      │
          │  • 3 follow-up      │
          │    questions        │
          │  • intent tag       │
          │  • latency_ms       │
          └─────────────────────┘
```

**Why this matters:**
- Pure SQL alone: "You have 12 days leave" — but can't explain policy nuances.
- Pure Vector RAG alone: Explains the policy beautifully — but can't tell you *your specific* balance.
- **Hybrid RAG**: Tells you your specific balance AND explains relevant policy in one response.

---

## 📦 Component Technology Map

```
┌──────────────────────┬──────────────────────┬──────────────────────┐
│     COMPONENT        │     TECHNOLOGY        │     KEY FEATURE      │
├──────────────────────┼──────────────────────┼──────────────────────┤
│ PerkChat Widget      │ Vanilla JS + CSS      │ Zero-dependency      │
│                      │ (ES6+, Custom Props)  │ Single <script> tag  │
├──────────────────────┼──────────────────────┼──────────────────────┤
│ Admin API            │ Node.js 20+ / Express │ Tenant provisioning  │
│                      │ pg, winston, helmet   │ Atomic onboarding    │
├──────────────────────┼──────────────────────┼──────────────────────┤
│ Chat Backend         │ Spring Boot 3.4.4     │ Hybrid RAG pipeline  │
│                      │ Spring AI 1.0.5       │ JWT auth + audit     │
├──────────────────────┼──────────────────────┼──────────────────────┤
│ Ingestion Pipeline   │ Spring Integration    │ Event-driven,        │
│                      │ Apache Tika 3.1.0     │ zero-code for ops    │
├──────────────────────┼──────────────────────┼──────────────────────┤
│ Relational Store     │ PostgreSQL 15+        │ HMAC audit chain     │
│                      │ Hikari pool (size 15) │ Generated columns    │
├──────────────────────┼──────────────────────┼──────────────────────┤
│ Vector Store         │ ChromaDB              │ Tenant-filtered      │
│                      │ (via Spring AI)       │ semantic search      │
├──────────────────────┼──────────────────────┼──────────────────────┤
│ Embedding Model      │ nomic-embed-text      │ 768-dim embeddings   │
│                      │ (via Ollama)          │ Low latency, local   │
├──────────────────────┼──────────────────────┼──────────────────────┤
│ Language Model       │ PerkLM (Llama 3.2 1B │ 89% HR domain acc    │
│                      │ LoRA fine-tuned,      │ 2 GB RAM, local      │
│                      │ GGUF Q4_K_M, Ollama) │ Free inference       │
└──────────────────────┴──────────────────────┴──────────────────────┘
```

---

## 🌐 Network & Port Reference

```
Developer Machine (localhost)
│
├── :3000   Admin API          (Node.js / Express)
├── :3001   Widget Dev Server  (Node.js static file server)
├── :5432   PostgreSQL         (DB server)
├── :8000   ChromaDB           (Vector store HTTP API)
├── :8080   Chat Backend       (Spring Boot)
└── :11434  Ollama             (PerkLM + nomic-embed-text inference)
```

---

## 📋 Architecture Decision Records (ADRs) — For Architects

| Decision | Choice | Rationale |
| :--- | :--- | :--- |
| LLM inference | Local Ollama | Zero cloud cost, GDPR, <2s latency |
| RAG strategy | Hybrid (SQL + Vector) | Structured data needs SQL; unstructured needs semantic search |
| JWT library | JJWT 0.12.6 (HS384) | Industry-standard, Spring-native, compact tokens |
| Vector store | ChromaDB | Lightweight, supports metadata filtering for multi-tenancy |
| Embedding model | nomic-embed-text | Best quality-performance ratio for local inference |
| Chunking | 800 tokens, 100 overlap | Matches Llama 3.2's sweet spot; aligns with PerkLM training |
| Audit trail | HMAC-SHA256 chain | Tamper-evident without a blockchain; compliance-ready |
| File ingestion | Spring Integration | Declarative, event-driven, no polling code needed |
| Mac networking | IPv6 `[::1]:8000` | ChromaDB binds to IPv6-only on macOS; bypasses DNS ambiguity |
| CSS theming | Custom Properties + `color-mix(oklch)` | Single `data-primary-color` auto-generates full theme |

---

<div align="center">
  <sub>Part of the <a href="README.md">PerkChat</a> ecosystem · © 2026 PerkChat Engineering</sub>
</div>
