# packages/server

Java 21 / Spring Boot microservices for Open Bank.

| Module | Responsibility |
| --- | --- |
| `common` | Shared JWT validation, security configuration, error envelope, and Kafka event records |
| `api-gateway` | Public API entry point and reverse proxy |
| `auth` | Registration, login, refresh-token rotation, logout |
| `accounts` | Account provisioning and authoritative balance mutations |
| `transfer` | Transfer initiation, idempotency, and status projection |
| `transactions` | Append-oriented transaction-history read model |

Build and test all services from the repository root:

```bash
./gradlew verify
```

Each database-backed service owns exactly one PostgreSQL database and applies
its own Flyway migrations at startup.
