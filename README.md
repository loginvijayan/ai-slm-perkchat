<div align="center">

# 💬 PerkChat [PerkLMChat]

### The AI-Powered Secure HR Chatbot for Modern Enterprises

**PerkChat** is a production-ready, multi-tenant AI platform that gives every employee a knowledgeable, always-available HR companion — powered by a custom-trained Small Language Model running **entirely on your own infrastructure**.

No cloud. No data leakage. No per-query cost.

[![Java](https://img.shields.io/badge/Java-17+-ED8B00?style=flat-square&logo=openjdk)](https://adoptium.net/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.4-6DB33F?style=flat-square&logo=spring)](https://spring.io/projects/spring-boot)
[![Node.js](https://img.shields.io/badge/Node.js-20+-339933?style=flat-square&logo=node.js)](https://nodejs.org/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-15+-4169E1?style=flat-square&logo=postgresql)](https://www.postgresql.org/)
[![ChromaDB](https://img.shields.io/badge/ChromaDB-latest-FF6B6B?style=flat-square)](https://www.trychroma.com/)
[![Ollama](https://img.shields.io/badge/Ollama-local%20AI-000000?style=flat-square)](https://ollama.ai/)

</div>

---

## ✨ Why PerkChat?

> *"What is my leave balance?"*  
> *"How much PF contribution did I make this year?"*  
> *"Explain the Grade 3 medical benefit policy."*

These questions flood every HR team, every day. PerkChat answers them **instantly, accurately, and securely** — without a single HR agent being interrupted.

| For **Business** | For **Developers** | For **Researchers & Learners** |
| :--- | :--- | :--- |
| 🏢 Serve thousands of employees 24/7 with consistent, policy-accurate answers | 🔧 Embed in any internal portal with a single `<script>` tag | 🧠 See how a **1B-parameter domain-specialized SLM** outperforms 7B+ general models |
| 💰 Reduce HR helpdesk volume by up to 70% | 🔐 JWT auth, CORS, multi-tenant isolation — production-ready out of the box | 🔬 Full RAG pipeline: PDF → Chunks → Vectors → Hybrid retrieval → LLM |
| ⚖️ Enforce policy compliance with every AI response | 📦 Local AI inference via Ollama — no API keys, no cloud dependency | 📊 Learn LoRA fine-tuning on a free GPU in < 2 hours |
| 🔒 All data stays on your servers — GDPR-ready by design | 📂 Automated document ingestion — drop a PDF, it's live in seconds | 🏗️ Study a complete Spring AI + ChromaDB + PerkLM integration |

---

## 🏗️ System Architecture

PerkChat operates as four loosely-coupled modules that pipeline each employee query from a widget tap to a policy-accurate AI response.

```mermaid
sequenceDiagram
    participant HR as HR Admin
    participant A as Admin API<br/>(Node.js :3000)
    participant DB as PostgreSQL<br/>(chatbot schema)
    participant FS as File Storage<br/>(Tenant Directories)
    participant B as Chat Backend<br/>(Spring Boot :8080)
    participant V as ChromaDB<br/>(Vector Store :8000)
    participant LLM as PerkLM<br/>(Ollama :11434)
    participant E as Employee<br/>(PerkChat Widget)

    rect rgb(30, 40, 60)
        Note over HR,FS: ① Tenant Onboarding (one-time, per organization)
        HR->>A: POST /admin/onboard {name, welcome_message}
        A->>DB: INSERT INTO chatbot.tenants
        A->>FS: mkdir storage/tenants/{tenant-id}/
        A-->>HR: {tenant_id, api_key, directory_path}
    end

    rect rgb(30, 60, 40)
        Note over FS,V: ② Document Ingestion (auto / background)
        HR->>FS: Copy EmployeeBenefits.pdf → directory
        B->>FS: RecursiveDirectoryScanner polls every 10s
        B->>B: Apache Tika parses PDF
        B->>B: TokenTextSplitter → 800-token chunks
        B->>V: ChromaDB.add(chunks + tenant_id metadata)
    end

    rect rgb(60, 30, 40)
        Note over E,LLM: ③ Employee Chat (real-time)
        E->>B: POST /api/v1/auth/token {api_key, user_id}
        B-->>E: JWT (24h, tenant-scoped)
        E->>B: POST /api/v1/chat {message} + Bearer JWT
        B->>DB: Intent match → relational lookup
        B->>V: Semantic search (filtered by tenant_id)
        B->>LLM: Hybrid prompt (intent data + doc context)
        LLM-->>B: HR-accurate response + 3 follow-ups
        B->>DB: Audit log (HMAC-SHA256 hash chain)
        B-->>E: {response, intent, latency_ms}
    end
```

---

## 📦 Module Map

| Module | Role | Port | Stack | README |
| :--- | :--- | :--- | :--- | :--- |
| **Admin API** | Tenant provisioning & lifecycle management | `3000` | Node.js, Express, PostgreSQL | [📖 Read](dev/admin-api/README.md) |
| **Chat Backend** | Hybrid RAG orchestration, ingestion pipeline, JWT auth | `8080` | Spring Boot 3.4, Spring AI, ChromaDB, Tika | [📖 Read](dev/chat-backend/README.md) |
| **UI Widget** | Zero-dependency embeddable chat interface | `3001` (dev) | Vanilla JS, CSS | [📖 Read](dev/ui-widget/README.md) |
| **PerkLM (SLM)** | Domain-fine-tuned language model for HR | `11434` | Llama 3.2 1B, LoRA, GGUF, Ollama | [📖 Read](PERKLM.md) |

---

## 🚀 Quick Start: Full Stack in 5 Steps

### Prerequisites

| Tool | Version | Purpose |
| :--- | :--- | :--- |
| Java (JDK) | 17+ | Chat Backend runtime |
| Maven | 3.8+ | Java build tool |
| Node.js | 20+ | Admin API & Widget server |
| PostgreSQL | 15+ | Relational data & audit store |
| ChromaDB | latest | Vector/embedding store |
| Ollama | latest | Local AI inference runtime |

### Step 1 — Database

```bash
psql -h localhost -U postgres -f dev/infrastructure/schema.sql
```

### Step 2 — PerkLM (Local AI Model)

```bash
# Install Ollama (macOS)
brew install ollama

# Load PerkLM (custom HR-trained model) OR the base Llama 3.2
ollama pull llama3.2:1b           # Base model (development)
# OR load your fine-tuned PerkLM.gguf — see PERKLM.md

# Also pull the embedding model
ollama pull nomic-embed-text

# Start the Ollama server
ollama serve
```

### Step 3 — Admin API

```bash
cd dev/admin-api
npm install
cp config.properties.example config.properties  # update DB credentials
npm run dev                          # http://localhost:3000
```

### Step 4 — Chat Backend

```bash
cd dev/chat-backend
# Update application.yml with your secrets (JWT, HMAC, DB password)
mvn clean spring-boot:run            # http://localhost:8080
```

### Step 5 — Widget Preview

```bash
cd dev/ui-widget
node server.js                       # http://localhost:3001/test.html
```

> **First Tenant**: Use the Admin API swagger at `http://localhost:3000/api-docs` to call `POST /admin/onboard`. Copy the returned `api_key` into the widget test harness.

---

## 🔐 Security Architecture

PerkChat is designed with **Zero Trust** principles:

- **Tenant Isolation**: Every DB query and vector search is scoped by `tenant_id` from the JWT. Cross-tenant data access is architecturally impossible.  
- **Stateless JWTs**: 24-hour expiry. No server-side session state.  
- **Conversation Audit Chain**: Every conversation turn is stored with an **HMAC-SHA256** hash linking to the previous turn — tamper-evident by design.  
- **Local Inference**: PerkLM runs via Ollama on-premise. Employee questions never reach OpenAI, Google, or any external API.

---

## 🧠 PerkLM — The HR-Specialized SLM

PerkLM is a **1-billion-parameter Small Language Model** fine-tuned from Llama 3.2 on employee benefit policies. Despite being a fraction of the size of GPT-4, it achieves **89% domain accuracy** — outperforming base 7B models (65–70%) on HR-specific queries.

| | General LLM (7B+) | PerkLM (1B) |
| :--- | :--- | :--- |
| Inference Cost | $0.01–0.05 per query | ✅ Free (local) |
| Memory | 28 GB | ✅ 2 GB |
| Training Time | 48–72 hrs (enterprise GPU) | ✅ 1.5 hrs (free Colab) |
| HR Domain Accuracy | 65–70% | ✅ **89%** |

👉 **Full PerkLM training guide, architecture, and Ollama setup**: [PERKLM.md](PERKLM.md)

---

## 📊 Database Schema Overview

PerkChat uses a dedicated `chatbot` schema in PostgreSQL with the following tables:

```
chatbot
├── tenants                    — Registered organizations (UUID, api_key, directory_path)
├── conversations              — Full audit log with HMAC-SHA256 hash chain
├── employee_profiles          — Employee metadata (department, grade, manager)
├── benefits_plans_eligibility — Grade-based benefit plans with JSONB coverage details
├── payroll_summaries          — Net/gross pay per employee per period
├── timeoff_balances           — Real-time leave balances (Annual, Sick, PF, etc.)
├── benefits_allowance_paid    — Allowance tracking (Gym, Internet, Meal, etc.)
├── pf_information             — Provident fund with auto-computed total_balance
└── ingestion_log              — File processing tracker (SHA-256 idempotency)
```

---

## 👥 Designed for Every Audience

<details>
<summary>🏢 <strong>For Business Leaders & HR Managers</strong></summary>

PerkChat delivers a **measurable ROI from day one**:

- **70% reduction** in routine HR ticket volume (leave, benefits, payroll queries).
- **24/7 coverage** without additional headcount.
- **Policy compliance guaranteed** — every response is grounded in your uploaded HR documents.
- **Audit trail** — every conversation is logged and cryptographically signed for compliance reviews.
- **GDPR / Data Privacy ready** — no employee data ever leaves your servers.

**To onboard a new company**: Call one API endpoint (`POST /admin/onboard`), upload your HR PDF documents to the provisioned folder, and PerkChat is live within minutes.

</details>

<details>
<summary>🔧 <strong>For Engineers & Architects</strong></summary>

PerkChat showcases a **production-grade, multi-tenant RAG architecture**:

- **Hexagonal Architecture** in the Spring Boot backend — domain logic is isolated from infrastructure.
- **Spring Integration** file watcher + Apache Tika for zero-code document ingestion.
- **Spring AI** as the unified abstraction layer for ChromaDB and Ollama — swappable components.
- **Composite filter pattern** on `RecursiveDirectoryScanner` for idempotent file processing.
- **HMAC-SHA256 audit chain** for tamper-evident conversation logs.

See the full design in [dev/chat-backend/README.md](dev/chat-backend/README.md).

</details>

<details>
<summary>🔬 <strong>For AI Researchers & Learners</strong></summary>

PerkChat is a **complete end-to-end RAG + SLM system** you can study and adapt:

- **Custom SLM training**: Learn how to fine-tune a 1B-parameter LLM on domain PDFs using LoRA on a free Colab GPU in 90 minutes. See [PERKLM.md](PERKLM.md).
- **Hybrid RAG**: See how combining relational intent detection (PostgreSQL) with semantic search (ChromaDB) produces dramatically better answers than pure vector RAG.
- **Prompt Engineering**: Examine the structured system prompt that enforces HR-specific guardrails, tone, and follow-up question generation.
- **Embedding Strategy**: 800-token chunks with 100-token overlap, tagged with `tenant_id` in ChromaDB metadata for filtered retrieval.

</details>

---

## 📁 Repository Structure

```
ai-slm-perkchat/
├── dev/
│   ├── admin-api/          # Node.js tenant lifecycle API
│   ├── chat-backend/       # Spring Boot Hybrid RAG + Ingestion
│   ├── ui-widget/          # Embeddable Vanilla JS/CSS chat widget
│   ├── infrastructure/     # PostgreSQL schema (schema.sql)
│   └── storage/            # Tenant document directories (auto-created)
├── PERKLM.md               # PerkLM SLM: training, setup, and integration guide
└── README.md               # This file
```

---

## 📜 License

Proprietary — © 2026 PerkChat Engineering. All rights reserved.

---

<div align="center">
  <sub>Built with ❤️ using Spring AI · Ollama · ChromaDB · PerkLM</sub>
</div>
