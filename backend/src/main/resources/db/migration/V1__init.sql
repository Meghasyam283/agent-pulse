-- agent-pulse initial schema (PostgreSQL)

CREATE TABLE users (
    id            UUID PRIMARY KEY,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    display_name  VARCHAR(120),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE projects (
    id          UUID PRIMARY KEY,
    owner_id    UUID NOT NULL REFERENCES users(id),
    name        VARCHAR(120) NOT NULL,
    environment VARCHAR(30) NOT NULL DEFAULT 'development',
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_projects_owner ON projects(owner_id);

CREATE TABLE agents (
    id         UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    name       VARCHAR(120) NOT NULL,
    framework  VARCHAR(60),
    model      VARCHAR(80),
    config     JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_agents_project ON agents(project_id);

CREATE TABLE api_keys (
    id         UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    name       VARCHAR(120) NOT NULL,
    key_prefix VARCHAR(12) NOT NULL,
    key_hash   VARCHAR(64) NOT NULL UNIQUE,
    revoked    BOOLEAN NOT NULL DEFAULT FALSE,
    expires_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_api_keys_project ON api_keys(project_id);

CREATE TABLE prompt_versions (
    id             UUID PRIMARY KEY,
    agent_id       UUID NOT NULL REFERENCES agents(id) ON DELETE CASCADE,
    version        INT NOT NULL,
    prompt_content TEXT NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (agent_id, version)
);

CREATE TABLE traces (
    id                UUID PRIMARY KEY,
    agent_id          UUID NOT NULL REFERENCES agents(id) ON DELETE CASCADE,
    external_trace_id VARCHAR(100) NOT NULL,
    status            VARCHAR(20) NOT NULL,          -- SUCCESS | ERROR
    input             JSONB,
    output            JSONB,
    duration_ms       BIGINT NOT NULL DEFAULT 0,
    input_tokens      INT NOT NULL DEFAULT 0,
    output_tokens     INT NOT NULL DEFAULT 0,
    cost_usd          NUMERIC(12,6) NOT NULL DEFAULT 0,
    model             VARCHAR(80),
    evaluation_run_id UUID,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (agent_id, external_trace_id)             -- idempotent ingestion
);
CREATE INDEX idx_traces_agent_created ON traces(agent_id, created_at DESC);
CREATE INDEX idx_traces_status ON traces(status);

CREATE TABLE spans (
    id             UUID PRIMARY KEY,
    trace_id       UUID NOT NULL REFERENCES traces(id) ON DELETE CASCADE,
    parent_span_id UUID,
    seq            INT NOT NULL,
    type           VARCHAR(20) NOT NULL,             -- LLM | TOOL | USER | RESPONSE
    name           VARCHAR(120) NOT NULL,
    input          JSONB,
    output         JSONB,
    status         VARCHAR(20) NOT NULL DEFAULT 'SUCCESS',
    error          TEXT,
    duration_ms    BIGINT NOT NULL DEFAULT 0,
    input_tokens   INT NOT NULL DEFAULT 0,
    output_tokens  INT NOT NULL DEFAULT 0
);
CREATE INDEX idx_spans_trace ON spans(trace_id, seq);

CREATE TABLE datasets (
    id          UUID PRIMARY KEY,
    project_id  UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    name        VARCHAR(120) NOT NULL,
    description TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_datasets_project ON datasets(project_id);

CREATE TABLE dataset_cases (
    id                UUID PRIMARY KEY,
    dataset_id        UUID NOT NULL REFERENCES datasets(id) ON DELETE CASCADE,
    name              VARCHAR(160) NOT NULL,
    input             TEXT NOT NULL,
    expected_behavior TEXT,
    expected_tools    JSONB NOT NULL DEFAULT '[]'::jsonb,
    forbidden_tools   JSONB NOT NULL DEFAULT '[]'::jsonb,
    expected_args     JSONB NOT NULL DEFAULT '{}'::jsonb,
    must_contain      JSONB NOT NULL DEFAULT '[]'::jsonb,
    must_not_contain  JSONB NOT NULL DEFAULT '[]'::jsonb
);
CREATE INDEX idx_cases_dataset ON dataset_cases(dataset_id);

CREATE TABLE evaluation_runs (
    id                UUID PRIMARY KEY,
    agent_id          UUID NOT NULL REFERENCES agents(id) ON DELETE CASCADE,
    dataset_id        UUID NOT NULL REFERENCES datasets(id),
    prompt_version_id UUID REFERENCES prompt_versions(id),
    status            VARCHAR(20) NOT NULL,          -- QUEUED|RUNNING|COMPLETED|FAILED|CANCELLED
    config            JSONB NOT NULL DEFAULT '{}'::jsonb,
    total_cases       INT NOT NULL DEFAULT 0,
    completed_cases   INT NOT NULL DEFAULT 0,
    passed_cases      INT NOT NULL DEFAULT 0,
    total_cost_usd    NUMERIC(12,6) NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    started_at        TIMESTAMPTZ,
    finished_at       TIMESTAMPTZ
);
CREATE INDEX idx_runs_agent ON evaluation_runs(agent_id, created_at DESC);

CREATE TABLE evaluation_results (
    id              UUID PRIMARY KEY,
    run_id          UUID NOT NULL REFERENCES evaluation_runs(id) ON DELETE CASCADE,
    case_id         UUID NOT NULL REFERENCES dataset_cases(id),
    trace_id        UUID REFERENCES traces(id),
    status          VARCHAR(20) NOT NULL,            -- PASS | FAIL | ERROR
    score           NUMERIC(5,2) NOT NULL DEFAULT 0,
    checks          JSONB NOT NULL DEFAULT '[]'::jsonb,
    feedback        TEXT,
    investigation   JSONB,
    UNIQUE (run_id, case_id)                         -- idempotent worker retries
);
CREATE INDEX idx_results_run ON evaluation_results(run_id);
