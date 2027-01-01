# agent-pulse

AI agent testing, tracing and evaluation platform: connect an agent, run a dataset against it,
see which cases passed, which failed, why, and what it cost.

> Work in progress. Stack: Angular, Spring Boot 4 (Java), PostgreSQL (JPA/Hibernate + Flyway), Claude API.

## Run the backend (no Docker needed)

```
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```
Uses an embedded PostgreSQL. With Docker, use `docker compose up -d db` and run without the `dev` profile.
