# agent-pulse

AI agent testing, tracing and evaluation platform: connect an agent, run a dataset against it,
see which cases passed, which failed, why, and what it cost.

> Work in progress. Stack: Angular, Spring Boot 4 (Java), PostgreSQL (JPA/Hibernate + Flyway), Claude API.

## Status

| Area | State |
|---|---|
| Auth (JWT), projects, agents, hashed API keys | done |
| Trace + span ingestion (redaction, cost, idempotent) | done |
| Sample support agent with 4 injectable bugs | done |
| Datasets + evaluation engine + LLM judge | next |
| Angular dashboard | planned |

## Run the backend (no Docker needed)

```
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev     # embedded PostgreSQL on :54329, API on :8080
./mvnw verify                                             # tests
```
With Docker: `docker compose up -d db`, then run without the `dev` profile.

## Try it

```
# 1. register -> JWT
curl -X POST localhost:8080/api/v1/auth/register -H 'Content-Type: application/json' \
     -d '{"email":"me@example.com","password":"password123"}'

# 2. create project + agent (use the JWT as Bearer token)
# POST /api/v1/projects                      {"name":"Demo"}
# POST /api/v1/projects/{id}/agents          {"name":"support","model":"mock-llm"}

# 3. run the built-in demo agent, optionally with injected bugs
# POST /api/v1/sample-agent/run
#   {"agentId":"...","message":"Where is my refund for A1002?","bugs":["PENDING_AS_COMPLETED"]}

# 4. inspect what happened
# GET /api/v1/traces            GET /api/v1/traces/{id}   (spans: USER, LLM, TOOL, RESPONSE)
```

External agents send traces with an API key: `POST /api/v1/ingest/traces` with header `X-API-Key: ap_...`
(create a key via `POST /api/v1/projects/{id}/api-keys`; it is shown once and stored only as a SHA-256 hash).

## Sample agent and injectable bugs

A deterministic, rule-based "LLM" customer-support agent (no API key needed) with four tools:
`getOrderDetails`, `getRefundStatus`, `createSupportTicket`, `sendCustomerNotification`.

| Bug | What goes wrong |
|---|---|
| `WRONG_TOOL` | asks about a refund, agent calls `getOrderDetails` |
| `PENDING_AS_COMPLETED` | refund is PENDING, agent says completed |
| `INVENT_DATA` | order not found / no id, agent makes up details |
| `TOOL_LOOP` | same tool called 5 times |

The evaluation engine (next milestone) is built to detect each of these.

## Security notes

- Tenant isolation: every query is scoped to the owning user's projects; cross-user access returns 404 (tested, including API keys and agent updates).
- API keys are hashed; trace payloads are scrubbed of secrets/emails before storage.
- `JWT_SECRET` (>= 32 bytes) is **required** outside the `dev`/`test` profiles: the app refuses to start with the placeholder.
- Login is timing-uniform for unknown emails; passwords over bcrypt's 72-byte limit are rejected, not truncated.
- Ingestion is API-key only (dashboard JWTs are not accepted there), body-size capped (2 MB, 500 spans), and
  idempotent per `(agentId, traceId)` even under concurrent retries. Clients cannot attach traces to evaluation runs.
- Redaction masks sensitive keys (`password`, `access_token`, `apiKey`, ...), bearer/`sk-` secrets, emails and
  Luhn-valid card numbers, and truncates pathologically deep payloads. Harmless fields like `inputTokens` are kept.
- Errors are always JSON; unexpected exceptions return a generic 500 (details only in server logs).

## Packaging

`./mvnw package` produces a ~59 MB jar. The embedded PostgreSQL used by the `dev` profile and tests is excluded from it
(it would add ~80 MB of binaries for every OS). Embedded Postgres is v14; docker-compose uses v16 - the schema uses only
features common to both.

## API summary (Day 1)

| Method | Path | Auth |
|---|---|---|
| POST | `/api/v1/auth/register`, `/auth/login` | none |
| GET | `/api/v1/users/me` | JWT |
| POST/GET | `/api/v1/projects`, `/projects/{id}` | JWT |
| POST/GET | `/api/v1/projects/{id}/agents`, GET/PATCH `/api/v1/agents/{id}` | JWT |
| POST/GET | `/api/v1/projects/{id}/api-keys`, DELETE `.../api-keys/{keyId}` (revoke) | JWT |
| POST | `/api/v1/ingest/traces` | API key |
| GET | `/api/v1/traces?agentId&status&page&size`, `/traces/{id}` | JWT |
| POST/GET | `/api/v1/sample-agent/run`, `/sample-agent/bugs` | JWT |
