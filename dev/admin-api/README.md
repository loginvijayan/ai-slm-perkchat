<div align="center">

# ⚙️ PerkChat — Admin API

### Tenant Lifecycle Management · Organization Provisioning · API Key Issuance

The **Admin API** is the control plane of PerkChat. It is the first service you interact with when onboarding a new organization — provisioning their secure data silo, generating their unique API key, and preparing the storage path where their HR documents will be ingested.

**Tech Stack**: Node.js · Express.js · PostgreSQL · Winston · Swagger UI

</div>

---

## 🎯 What Does It Do? (Business Context)

Every company using PerkChat is a **tenant** — a fully isolated organizational unit with its own:

- Unique `tenant_id` (UUID)
- Cryptographically-generated `api_key` (64-character hex, 256-bit entropy)
- Dedicated file system directory for HR document storage
- Custom `welcome_message` shown to employees when they open the chatbot

The Admin API handles the **full lifecycle** of these tenants:

| Operation | Description |
| :--- | :--- |
| **Onboard** | Register a new company, generate credentials, create storage path |
| **List** | View all active tenants and their metadata |
| **Delete** | Decommission a tenant, removing their database record |

> ⚠️ All endpoints are **protected by a shared admin token** (`x-admin-token` header). This API is for internal/operator use only — never expose it to the public internet.

---

## 🏗️ Architecture

```
┌─────────────────────────────────┐
│       Admin Operator / CI       │
└────────────────┬────────────────┘
                 │ HTTP (x-admin-token)
                 ▼
┌─────────────────────────────────┐
│    Express.js Server (:3000)    │
│  ┌───────────────────────────┐  │
│  │  POST /admin/onboard      │  │
│  │  GET  /admin/tenants      │  │  ← Routers
│  │  DEL  /admin/tenants/:id  │  │
│  └───────────────────────────┘  │
│  ┌───────────────────────────┐  │
│  │  requireAdminToken        │  │  ← Auth Middleware
│  │  express-validator        │  │  ← Input Validation
│  │  Winston Logger           │  │  ← Structured Logging
│  └───────────────────────────┘  │
└───────┬────────────┬────────────┘
        │            │
        ▼            ▼
  PostgreSQL    Local File System
  (chatbot.tenants)  (./storage/tenants/{uuid}/)
```

---

## 🔧 Developer Setup

### Prerequisites

- **Node.js** v18.0.0 or higher
- **PostgreSQL** 15+ running with the `chatbot` schema initialized:
  ```bash
  psql -h localhost -U postgres -f ../infrastructure/schema.sql
  ```

### Installation

```bash
# From the repo root
cd dev/admin-api

# Install all dependencies (no global installs needed)
npm install
```

### Configuration

The server reads from environment variables. Create a `.env` file in `dev/admin-api/`:

```env
# PostgreSQL connection
DB_HOST=localhost
DB_PORT=5432
DB_USER=postgres
DB_PASSWORD=postgres
DB_NAME=postgres

# Admin authentication token
# 🔑 Change this immediately for any shared environment
ADMIN_TOKEN=sentinel-admin-2024

# Where tenant document directories will be created
# This path must be readable by the Chat Backend too
TENANT_STORAGE_ROOT=../storage/tenants

# Port (default: 3000)
PORT=3000
```

| Variable | Default | Required | Description |
| :--- | :--- | :--- | :--- |
| `DB_HOST` | `localhost` | Yes | PostgreSQL hostname |
| `DB_PORT` | `5432` | No | PostgreSQL port |
| `DB_USER` | `postgres` | Yes | DB username |
| `DB_PASSWORD` | `postgres` | Yes | DB password |
| `DB_NAME` | `postgres` | Yes | Database name |
| `ADMIN_TOKEN` | `sentinel-admin-2024` | **Change in prod!** | Shared secret for admin endpoints |
| `TENANT_STORAGE_ROOT` | `./storage/tenants` | Yes | Base path for tenant document directories |
| `PORT` | `3000` | No | HTTP listen port |

### Running the Server

```bash
# Development (auto-reload on file changes)
npm run dev

# Production
npm start
```

Server starts at: **[http://localhost:3000](http://localhost:3000)**  
Swagger UI: **[http://localhost:3000/api-docs](http://localhost:3000/api-docs)**

---

## 📡 API Reference

All requests require the header:
```
x-admin-token: <your-admin-token>
```

---

### `POST /admin/onboard`
**Provision a new organization (tenant) on PerkChat.**

**Request:**
```json
{
  "name": "AtoZ Corp",
  "welcome_message": "Hi! I'm your AtoZ Corp HR assistant. How can I help?"
}
```

**Response `201 Created`:**
```json
{
  "message": "Tenant onboarded successfully.",
  "tenant": {
    "id": "8dfde430-2879-43dd-b1e6-ac2166542e85",
    "name": "AtoZ Corp",
    "api_key": "a3f1bc...64-char-hex...",
    "welcome_message": "Hi! I'm your AtoZ Corp HR assistant. How can I help?",
    "directory_path": "./storage/tenants/8dfde430-2879-43dd-b1e6-ac2166542e85",
    "created_at": "2026-04-10T08:00:00.000Z"
  },
  "instructions": {
    "next_step": "Upload documents to: ./storage/tenants/8dfde430.../",
    "chat_header": "Use the api_key as the data-api-key in the PerkChat widget."
  }
}
```

**Error Responses:**
| Code | Reason |
| :--- | :--- |
| `400` | Validation error (missing `name`, too long, etc.) |
| `401` | Missing or invalid `x-admin-token` |
| `409` | Tenant with this name already exists |

**What happens internally:**
1. Validates input using `express-validator`
2. Checks for duplicate tenant name in DB
3. Creates the physical storage directory at `TENANT_STORAGE_ROOT/{tenant-id}/`
4. Inserts the tenant record in a PostgreSQL transaction
5. Rolls back the directory creation if the DB insert fails — atomic!

---

### `GET /admin/tenants`
**List all onboarded tenants.** (`api_key` is intentionally excluded from this response.)

**Response `200 OK`:**
```json
{
  "tenants": [
    {
      "id": "8dfde430-...",
      "name": "AtoZ Corp",
      "welcome_message": "Hi! I'm your AtoZ Corp HR assistant...",
      "directory_path": "./storage/tenants/8dfde430-...",
      "created_at": "2026-04-10T08:00:00Z"
    }
  ],
  "total": 1
}
```

---

### `DELETE /admin/tenants/:id`
**Decommission a tenant.** This removes the database record. It does **not** delete the storage directory (document archiving is left to the operator).

**Response `200 OK`:**
```json
{
  "message": "Tenant 'AtoZ Corp' deleted.",
  "id": "8dfde430-..."
}
```

---

## 🛠️ Technology Stack

| Library | Version | Role |
| :--- | :--- | :--- |
| `express` | 4.19.x | HTTP server and router |
| `pg` | 8.12.x | PostgreSQL client with connection pooling (max 10) |
| `express-validator` | 7.1.x | Declarative request validation |
| `winston` | 3.13.x | Structured JSON logging |
| `helmet` | 7.1.x | HTTP security headers |
| `express-rate-limit` | 7.3.x | Brute-force protection on admin endpoints |
| `swagger-ui-express` | 5.0.x | Interactive API documentation |
| `uuid` | 10.0.x | RFC 4122 UUID v4 generation for tenant IDs |
| `cors` | 2.8.x | Cross-Origin Resource Sharing |
| `nodemon` | 3.1.x | Dev-mode auto-reload |

---

## 🔐 Security Notes

- **Never expose this API publicly.** It is an operator-only control plane.
- The **`ADMIN_TOKEN`** is a shared secret. Rotate it immediately if compromised.
- API keys returned by `/onboard` are **raw 64-char hex strings**. Store them securely — they are the only credential an organization's widget needs to authenticate.
- All operations are **logged** with Winston including IP, timestamp, and outcome.

---

## 📁 Project Structure

```
admin-api/
├── server.js               — Express server bootstrap, middleware registration
├── logger.js               — Winston logger configuration
├── config.properties       — Fallback configuration (see .env for runtime)
├── middleware/
│   └── auth.middleware.js  — requireAdminToken middleware
├── routes/
│   └── onboard.routes.js   — All 3 admin endpoints
└── swagger/
    └── swagger.yaml        — OpenAPI 3.0 specification
```

---

<div align="center">
  <sub>Part of the <a href="../../README.md">PerkChat</a> ecosystem · © 2026 PerkChat Engineering</sub>
</div>
