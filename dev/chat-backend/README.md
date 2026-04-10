<div align="center">

# 🧠 PerkChat — Chat Backend

### Hybrid RAG Orchestration · Document Ingestion Pipeline · Secure Chat API

The **Chat Backend** is the intelligence engine of PerkChat. It connects employees' questions to two distinct knowledge sources — **structured employee data** (PostgreSQL) and **unstructured HR documents** (ChromaDB) — then synthesizes a precise, policy-grounded answer using the **PerkLM** language model.

**Tech Stack**: Spring Boot 3.4.4 · Spring AI 1.0.5 · ChromaDB · Apache Tika · Ollama · PostgreSQL · Java 17

</div>

---

## 🧩 Two Modules in One

The Chat Backend contains two autonomous but complementary sub-systems:

| Sub-system | What it does |
| :--- | :--- |
| **Module B — Document Ingestion** | Watches tenant directories for new files, parses them with Apache Tika, chunks the text, generates embeddings, and stores them in ChromaDB. Fully automatic. |
| **Module C — Hybrid RAG Chat** | Accepts employee messages, detects intent, runs dual retrieval (SQL + vector), synthesizes a prompt, calls PerkLM, and returns a structured response with follow-up questions. |

---

## ⚡ The Hybrid RAG Pipeline — For Architects & Researchers

Pure vector RAG (ChromaDB only) is good for "what does the policy say?" questions. But HR queries are often personal: *"What is **my** leave balance?"* or *"What is **my** PF contribution?"* — questions that require real-time structured data, not just document chunks.

PerkChat solves this with a **two-stage hybrid retrieval**:

```
Employee Message: "What is my leave balance and the leave policy?"
        │
        ▼
┌─────────────────────────────────────────┐
│  Stage 1: Intent Detection              │
│  → Detected: LEAVE_BALANCE              │
│  → SQL: SELECT * FROM timeoff_balances  │
│         WHERE user_id = ? AND tenant_id = ?│
│  → Result: {Annual: 12 days remaining}  │
└───────────────────┬─────────────────────┘
                    │
                    ▼
┌─────────────────────────────────────────┐
│  Stage 2: Semantic Vector Search        │
│  → ChromaDB: similarity_search(         │
│      query=message, topK=5,             │
│      filter={tenant_id: "uuid"})        │
│  → Result: 5 document chunks from       │
│    EmployeeBenefits.pdf relevant to     │
│    "leave policy" and "annual leave"    │
└───────────────────┬─────────────────────┘
                    │
                    ▼
┌─────────────────────────────────────────┐
│  Stage 3: Hybrid Prompt Synthesis       │
│  System: "You are PerkBot, HR           │
│  assistant for AtoZ Corp.               │
│  ## Live Data: Annual: 12 remaining     │
│  ## Policy Docs: [5 chunks]             │
│  ## Instructions: Answer accurately..." │
└───────────────────┬─────────────────────┘
                    │
                    ▼
┌─────────────────────────────────────────┐
│  Stage 4: PerkLM Inference (Ollama)     │
│  → Temperature: 0.3 (factual)           │
│  → Context window: 8,192 tokens         │
│  → Response + 3 follow-up suggestions  │
└─────────────────────────────────────────┘
```

**Result**: An answer that combines real-time employee-specific data with policy-accurate context — something neither pure SQL nor pure vector RAG can achieve alone.

---

## 📂 Document Ingestion Pipeline — For Engineers

The ingestion pipeline is **event-driven and fully automatic**. When an HR admin drops a PDF into a tenant's directory, it's indexed in ChromaDB within seconds — no manual API call required.

```
📁 storage/tenants/{tenant-uuid}/EmployeeBenefits.pdf
        │
        │  (Spring Integration: RecursiveDirectoryScanner, polls every 10s)
        ▼
┌─────────────────┐
│   Apache Tika   │  — Extracts text from PDF/DOCX/XLSX/TXT/HTML/PPTX
└────────┬────────┘
         │
         ▼
┌────────────────────────┐
│  TokenTextSplitter     │  — 800-token chunks, 100-token overlap
│  (Spring AI)           │
└────────┬───────────────┘
         │
         ▼
┌────────────────────────┐
│  Metadata Enrichment   │  — Adds: tenant_id, source filename, ingested_at
└────────┬───────────────┘
         │
         ▼
┌────────────────────────┐
│  ChromaDB VectorStore  │  — Embedding via nomic-embed-text (Ollama)
│  (Spring AI)           │  — Stored with tenant_id filter for isolation
└────────┬───────────────┘
         │
         ▼
┌────────────────────────┐
│  ingestion_log table   │  — SHA-256 checksum recorded for idempotency
│  (PostgreSQL)          │
└────────────────────────┘
```

**Key design decisions:**

- **`AcceptOnceFileListFilter`**: Prevents the same file from being re-processed on restarts.
- **`CompositeFileListFilter`** on `RecursiveDirectoryScanner` (not on `FileReadingMessageSource`) — required by Spring Integration's external scanner contract.
- **SHA-256 idempotency**: If the same PDF is copied again with the same content, `ingestion_log` detects it and skips — no duplicate embeddings.
- **Tenant isolation**: Every chunk stored in ChromaDB has a `tenant_id` metadata field. Vector search always filters by this field — a tenant can never retrieve another tenant's documents.

---

## 🔧 Developer Setup

### Prerequisites

| Dependency | Version | Notes |
| :--- | :--- | :--- |
| Java (JDK) | 17+ | Verify: `java -version` |
| Maven | 3.8+ | Verify: `mvn -version` |
| PostgreSQL | 15+ | With `chatbot` schema applied |
| ChromaDB | latest | Default port 8000 |
| Ollama | latest | With `PerkLM` and `nomic-embed-text` loaded |

### Start ChromaDB

```bash
# Using pip
pip install chromadb
chroma run --port 8000

# Using Docker
docker run -p 8000:8000 chromadb/chroma
```

> ⚠️ **macOS Note**: ChromaDB binds exclusively to IPv6 (`::1`) on macOS. `VectorStoreConfig.java` handles this automatically by using `http://[::1]:8000` instead of `localhost`.

### Pull Ollama Models

```bash
# Chat model (PerkLM custom or base Llama)
ollama pull llama3.2:1b          # Development / fallback

# Embedding model (required for ChromaDB ingestion)
ollama pull nomic-embed-text

# Start Ollama
ollama serve
```

### Build & Run

```bash
cd dev/chat-backend
mvn clean spring-boot:run
```

Server starts at: **[http://localhost:8080](http://localhost:8080)**  
Swagger UI: **[http://localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html)**  
Health check: **[http://localhost:8080/actuator/health](http://localhost:8080/actuator/health)**

---

## ⚙️ Configuration Reference (`application.yml`)

| Property | Default | Description |
| :--- | :--- | :--- |
| `spring.ai.ollama.base-url` | `http://localhost:11434` | Ollama API endpoint |
| `spring.ai.ollama.chat.options.model` | `PerkLM` | LLM model name in Ollama registry |
| `spring.ai.ollama.chat.options.temperature` | `0.3` | Lower = more factual/consistent responses |
| `spring.ai.ollama.chat.options.num-ctx` | `8192` | Context window in tokens |
| `spring.ai.ollama.embedding.options.model` | `nomic-embed-text` | Embedding model for vector store |
| `spring.ai.vectorstore.chroma.collection-name` | `perkchat_default` | ChromaDB collection |
| `sentinel.ingestion.watch-root` | `./storage/tenants` | Root directory watched for files |
| `sentinel.ingestion.polling-interval-ms` | `10000` | Scan interval (10 seconds) |
| `sentinel.chat.bot-name` | `PerkBot` | Name used in all LLM system prompts |
| `sentinel.chat.max-vector-results` | `5` | Top-K chunks retrieved from ChromaDB |
| `sentinel.chat.follow-up-questions` | `3` | Follow-up questions appended to each response |
| `sentinel.jwt.expiration-ms` | `86400000` | JWT validity period (24 hours) |

---

## 📡 API Reference

### `POST /api/v1/auth/token`
**Exchange a tenant API key for a session JWT.**

Public endpoint — no auth required.

```json
// Request
{ "apiKey": "a3f1bc...64-char...", "userId": "john.doe@company.com" }

// Response 200 OK
{
  "token": "eyJhbGciOiJIUzM4NCJ9...",
  "welcome_message": "Hi! I'm your AtoZ Corp HR assistant."
}
```

---

### `POST /api/v1/chat`
**Send a message and receive a hybrid RAG response.**

Requires: `Authorization: Bearer <jwt>`

```json
// Request
{ "message": "What is my annual leave balance?", "sessionId": "opt-session-uuid" }

// Response 200 OK
{
  "sessionId": "...",
  "response": "Based on your records, you have **12 days** of Annual Leave remaining...\n\nYou might also ask:\n1. How do I apply for leave?\n2. Can I carry over my leave balance?\n3. What is the encashment policy for unused leave?",
  "intent": "LEAVE_BALANCE",
  "latencyMs": 1842
}
```

---

## 🔐 Security Architecture

| Layer | Implementation |
| :--- | :--- |
| Authentication | `JwtAuthenticationFilter` validates JWT on every request, populates `TenantContextHolder` |
| Tenant Isolation | All DB queries and ChromaDB searches are parameterized by `tenant_id` extracted from JWT |
| Conversation Audit | HMAC-SHA256 hash chain links each conversation turn — tamper-evident |
| CORS | `JwtSecurityConfig` configures explicit allowed origins for widget/portal domains |
| Secrets | JWT secret and HMAC key are externalized — override in production via env vars |

---

## 🛠️ Technology Stack

| Library | Version | Role |
| :--- | :--- | :--- |
| Spring Boot | 3.4.4 | Application framework |
| Spring AI | 1.0.5 | LLM client, vector store, document readers |
| Spring Integration | 6.x | File watcher and event-driven ingestion pipeline |
| Apache Tika | 3.1.0 | Multi-format document parser (PDF, DOCX, XLSX…) |
| ChromaDB (via Spring AI) | latest | Vector store for semantic search |
| Ollama (via Spring AI) | latest | Local LLM and embedding inference |
| PostgreSQL + Hikari | 15+ | Relational store, connection pool size 15 |
| Flyway | 10.x | Schema version management |
| JJWT | 0.12.6 | JWT generation and validation |
| SpringDoc OpenAPI | 2.8.3 | Swagger UI for `/swagger-ui/index.html` |
| Lombok | latest | Boilerplate reduction |

---

## 📁 Project Structure

```
chat-backend/src/main/java/com/perkchat/sentinel/
├── SentinelApplication.java         — Spring Boot entry point
├── audit/
│   └── ConversationAuditService.java — HMAC-SHA256 hash-chain audit logging
├── auth/
│   └── AuthController.java          — POST /api/v1/auth/token
├── chat/
│   ├── ChatController.java           — POST /api/v1/chat
│   ├── ChatService.java              — 5-stage Hybrid RAG orchestrator
│   ├── IntentMatcherService.java     — Rule-based intent classification
│   ├── ChatRequest.java / ChatResponse.java / IntentResult.java
├── config/
│   ├── VectorStoreConfig.java        — ChromaDB with IPv6 socket factory (macOS fix)
│   └── OpenApiConfig.java            — SpringDoc: JWT bearerAuth scheme definition
├── domain/
│   ├── entity/                       — JPA entities (Tenant, Conversation, etc.)
│   └── repository/                   — Spring Data JPA repositories
├── ingestion/
│   ├── FileIngestionService.java     — Spring Integration flow + Tika pipeline
│   ├── IngestionLogService.java      — Idempotency tracking via SHA-256
│   └── IngestionLogRepository.java
└── security/
    ├── JwtSecurityConfig.java        — Spring Security filter chain + CORS
    ├── JwtAuthenticationFilter.java  — Per-request JWT validation
    ├── JwtTokenProvider.java         — Token issue + validation
    └── TenantContextHolder.java      — Thread-local tenant/user context
```

---

<div align="center">
  <sub>Part of the <a href="../../README.md">PerkChat</a> ecosystem · © 2026 PerkChat Engineering</sub>
</div>
