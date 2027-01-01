-- Integrity hardening (V1 is already published, so changes go in a new migration).

-- A trace attached to an evaluation run must reference a real run; deleting a run keeps the trace.
ALTER TABLE traces
    ADD CONSTRAINT fk_traces_evaluation_run
    FOREIGN KEY (evaluation_run_id) REFERENCES evaluation_runs(id) ON DELETE SET NULL;
CREATE INDEX idx_traces_run ON traces(evaluation_run_id) WHERE evaluation_run_id IS NOT NULL;

-- Closed vocabularies enforced by the database, not only by the API.
ALTER TABLE traces            ADD CONSTRAINT ck_traces_status  CHECK (status IN ('SUCCESS', 'ERROR'));
ALTER TABLE spans             ADD CONSTRAINT ck_spans_status   CHECK (status IN ('SUCCESS', 'ERROR'));
ALTER TABLE spans             ADD CONSTRAINT ck_spans_type     CHECK (type IN ('LLM', 'TOOL', 'USER', 'RESPONSE', 'OTHER'));
ALTER TABLE evaluation_runs   ADD CONSTRAINT ck_runs_status    CHECK (status IN ('QUEUED', 'RUNNING', 'COMPLETED', 'FAILED', 'CANCELLED'));
ALTER TABLE evaluation_results ADD CONSTRAINT ck_results_status CHECK (status IN ('PASS', 'FAIL', 'ERROR'));

-- Counters can never go negative.
ALTER TABLE traces ADD CONSTRAINT ck_traces_nonneg CHECK (duration_ms >= 0 AND input_tokens >= 0 AND output_tokens >= 0 AND cost_usd >= 0);
ALTER TABLE spans  ADD CONSTRAINT ck_spans_nonneg  CHECK (duration_ms >= 0 AND input_tokens >= 0 AND output_tokens >= 0);

-- Dashboard queries filter by status per agent over time.
CREATE INDEX idx_traces_agent_status_created ON traces(agent_id, status, created_at DESC);
