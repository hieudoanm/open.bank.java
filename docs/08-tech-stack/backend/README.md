# Open Bank — Backend Implementation Notes

The backend is a Java 21/Spring Boot microservices system under
`packages/server/`:

| Module | Responsibility |
| --- | --- |
| `common` | Shared JWT authentication, security defaults, error envelope, Kafka event contracts |
| `api-gateway` | Public HTTP entry point and reverse proxy |
| `auth` | Registration, login, refresh-token rotation, logout |
| `accounts` | Account provisioning, balances, balance mutation |
| `transfer` | Transfer initiation, idempotency, status aggregate |
| `transactions` | Transaction-history read model |

## Technology

| Area | Implementation |
| --- | --- |
| Language | Java 21 |
| Framework | Spring Boot 3.5, Spring MVC, Spring Security |
| Persistence | PostgreSQL, Spring Data JPA, Flyway |
| Messaging | Apache Kafka in KRaft mode, Spring Kafka |
| Build | Gradle wrapper, one multi-module root build |
| Tests | JUnit 5, Spring Boot test/Mockito where useful |

PostgreSQL is the implementation decision for this repository. Older documents
in this folder that describe Cassandra, ZooKeeper, CQL, or lightweight
transactions are historical design notes, not current backend instructions.
Current agent-facing implementation rules are in
[`docs/agent-rules/backend.md`](../../agent-rules/backend.md).

## Shared rules

1. Money is integer minor units (`long` cents), never floating point.
2. Each microservice owns exactly one PostgreSQL database and never accesses
   another service's database.
3. Balance mutation belongs only to `accounts` and runs in a database
   transaction with pessimistic row locking.
4. Kafka consumers are idempotent and persist processed event IDs.
5. Mutating transfer creation requires an `Idempotency-Key` header.
6. Public API routes are under `/api/v1` through the gateway.
7. `/internal/**` routes require the shared `X-Internal-Token` credential.
8. Passwords use BCrypt; refresh tokens are persisted only as hashes.
9. Controllers stay thin; business logic belongs in services.
10. Backend validation is `./gradlew verify` from the repository root.
