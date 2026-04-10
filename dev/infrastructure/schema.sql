-- ============================================================
-- PerkChat (Project Sentinel) - PostgreSQL Schema
-- Schema: chatbot
-- Created: 2026-04-09
-- ============================================================

CREATE SCHEMA IF NOT EXISTS chatbot;
SET search_path TO chatbot;

-- Enable pgcrypto for UUID generation
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- ====================
-- CORE TABLES
-- ====================

-- Tenants Table: Represents each onboarded organization
CREATE TABLE IF NOT EXISTS chatbot.tenants (
    id              UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    name            VARCHAR(255)        NOT NULL UNIQUE,
    api_key         VARCHAR(512)        NOT NULL UNIQUE,
    welcome_message TEXT                NOT NULL DEFAULT 'Hello! How can I assist you today?',
    directory_path  VARCHAR(1024)       NOT NULL,
    created_at      TIMESTAMPTZ         NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_tenants_api_key ON chatbot.tenants(api_key);

-- Conversations Table: Full audit trail with hash-chained integrity
CREATE TABLE IF NOT EXISTS chatbot.conversations (
    id              UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    tenant_id       UUID                NOT NULL REFERENCES chatbot.tenants(id) ON DELETE CASCADE,
    session_id      VARCHAR(255)        NOT NULL,
    user_id         VARCHAR(255)        NOT NULL,
    message         TEXT                NOT NULL,
    response        TEXT,
    metadata        JSONB,
    audit_hash      VARCHAR(512)        NOT NULL,  -- SHA-256 HMAC hash chain
    timestamp       TIMESTAMPTZ         NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_conversations_tenant_id  ON chatbot.conversations(tenant_id);
CREATE INDEX idx_conversations_session_id ON chatbot.conversations(session_id);
CREATE INDEX idx_conversations_user_id    ON chatbot.conversations(user_id);
CREATE INDEX idx_conversations_timestamp  ON chatbot.conversations(timestamp DESC);

-- ====================
-- ORGANIZATIONAL DATA TABLES (Intent-Based)
-- ====================

-- Benefits Plans & Eligibility
CREATE TABLE IF NOT EXISTS chatbot.benefits_plans_eligibility (
    id                  UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    tenant_id           UUID            NOT NULL REFERENCES chatbot.tenants(id),
    plan_name           VARCHAR(255)    NOT NULL,
    grade_level         VARCHAR(100)    NOT NULL,
    min_tenure_months   INT             NOT NULL DEFAULT 0,
    coverage_details    JSONB,
    status              VARCHAR(50)     NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'inactive', 'draft')),
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_benefits_tenant_id ON chatbot.benefits_plans_eligibility(tenant_id);
CREATE INDEX idx_benefits_grade     ON chatbot.benefits_plans_eligibility(grade_level);

-- Payroll Summaries
CREATE TABLE IF NOT EXISTS chatbot.payroll_summaries (
    id                      UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    tenant_id               UUID            NOT NULL REFERENCES chatbot.tenants(id),
    user_id                 VARCHAR(255)    NOT NULL,
    last_pay_date           DATE            NOT NULL,
    gross_salary            NUMERIC(15, 2)  NOT NULL,
    net_pay                 NUMERIC(15, 2)  NOT NULL,
    tax_declarations_link   VARCHAR(2048),
    created_at              TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_payroll_tenant_user ON chatbot.payroll_summaries(tenant_id, user_id);
CREATE INDEX idx_payroll_pay_date    ON chatbot.payroll_summaries(last_pay_date DESC);

-- Time-Off Balances
CREATE TABLE IF NOT EXISTS chatbot.timeoff_balances (
    id                  UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    tenant_id           UUID            NOT NULL REFERENCES chatbot.tenants(id),
    user_id             VARCHAR(255)    NOT NULL,
    leave_type          VARCHAR(50)     NOT NULL CHECK (leave_type IN ('Annual', 'Sick', 'Maternity', 'Paternity', 'Compensatory')),
    total_entitled      INT             NOT NULL DEFAULT 0,
    consumed            INT             NOT NULL DEFAULT 0,
    remaining           INT             GENERATED ALWAYS AS (total_entitled - consumed) STORED,
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_timeoff_tenant_user ON chatbot.timeoff_balances(tenant_id, user_id);
CREATE UNIQUE INDEX idx_timeoff_user_leave ON chatbot.timeoff_balances(user_id, leave_type, tenant_id);

-- Benefits Allowance Paid
CREATE TABLE IF NOT EXISTS chatbot.benefits_allowance_paid (
    id                  UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    tenant_id           UUID            NOT NULL REFERENCES chatbot.tenants(id),
    user_id             VARCHAR(255)    NOT NULL,
    allowance_type      VARCHAR(100)    NOT NULL CHECK (allowance_type IN ('Gym', 'Internet', 'Travel', 'Meal', 'Phone')),
    amount              NUMERIC(15, 2)  NOT NULL,
    payout_cycle        VARCHAR(50)     NOT NULL DEFAULT 'Monthly',
    last_processed_date DATE,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_allowance_tenant_user ON chatbot.benefits_allowance_paid(tenant_id, user_id);

-- Employee Profiles
CREATE TABLE IF NOT EXISTS chatbot.employee_profiles (
    user_id             VARCHAR(255)    NOT NULL,
    tenant_id           UUID            NOT NULL REFERENCES chatbot.tenants(id),
    department          VARCHAR(255)    NOT NULL,
    designation         VARCHAR(255)    NOT NULL,
    joining_date        DATE            NOT NULL,
    reporting_manager_id VARCHAR(255),
    insurance_id        VARCHAR(255),
    email               VARCHAR(512),
    status              VARCHAR(50)     NOT NULL DEFAULT 'active',
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_id, tenant_id)
);
CREATE INDEX idx_employee_tenant_id  ON chatbot.employee_profiles(tenant_id);
CREATE INDEX idx_employee_dept       ON chatbot.employee_profiles(department);
CREATE INDEX idx_employee_manager    ON chatbot.employee_profiles(reporting_manager_id);

-- PF (Provident Fund) Information
CREATE TABLE IF NOT EXISTS chatbot.pf_information (
    id                          UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    tenant_id                   UUID            NOT NULL REFERENCES chatbot.tenants(id),
    user_id                     VARCHAR(255)    NOT NULL,
    uan_number                  VARCHAR(100)    UNIQUE,
    pf_account_number           VARCHAR(100),
    employee_contribution       NUMERIC(15, 2)  NOT NULL DEFAULT 0,
    employer_contribution       NUMERIC(15, 2)  NOT NULL DEFAULT 0,
    vpf_contribution            NUMERIC(15, 2)  NOT NULL DEFAULT 0,
    pension_fund_contribution   NUMERIC(15, 2)  NOT NULL DEFAULT 0,
    total_balance               NUMERIC(15, 2)  GENERATED ALWAYS AS (
                                    employee_contribution + employer_contribution + vpf_contribution
                                ) STORED,
    last_update_date            DATE,
    nominee_name                VARCHAR(255),
    created_at                  TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_pf_tenant_user ON chatbot.pf_information(tenant_id, user_id);
CREATE UNIQUE INDEX idx_pf_uan ON chatbot.pf_information(uan_number) WHERE uan_number IS NOT NULL;

-- ====================
-- AUDITING & HOUSEKEEPING
-- ====================

-- Ingestion Tracking: Prevents re-processing of same files
CREATE TABLE IF NOT EXISTS chatbot.ingestion_log (
    id              UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    tenant_id       UUID            NOT NULL REFERENCES chatbot.tenants(id),
    file_path       VARCHAR(2048)   NOT NULL,
    file_hash       VARCHAR(512)    NOT NULL,
    status          VARCHAR(50)     NOT NULL DEFAULT 'processed' CHECK (status IN ('processed', 'failed', 'skipped')),
    processed_at    TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    error_message   TEXT
);
CREATE UNIQUE INDEX idx_ingestion_tenant_file ON chatbot.ingestion_log(tenant_id, file_hash);

-- ============================================================
-- END OF SCHEMA
-- ============================================================
