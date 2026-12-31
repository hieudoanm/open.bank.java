# Open Bank — Java Best Practices

_Backend · part of the [Open Bank tech stack](../../08-tech-stack.md) decision
record · see the [backend index](./README.md)._

## 1. Documents

| Document                                   | Covers                                                     |
| ------------------------------------------ | ---------------------------------------------------------- |
| [`structure.md`](./structure.md)           | Project structure, code organization, dependency injection |
| [`error-handling.md`](./error-handling.md) | Error types, error response envelope                       |
| [`cassandra.md`](./cassandra.md)           | Parameterised queries, lightweight transactions (LWTs)     |
| [`configuration.md`](./configuration.md)   | Configuration structure, required env vars                 |
| [`testing.md`](./testing.md)               | Unit tests, integration tests with real Cassandra/Kafka    |
| [`observability.md`](./observability.md)   | Structured logging, Prometheus metrics                     |
| [`code-style.md`](./code-style.md)         | Java code style, linting rules                             |

## 2. Project Structure

Each service lives under `packages/server/` in the Gradle build:

| Path                              | Purpose                              |
| --------------------------------- | ------------------------------------ |
| `src/main/java/.../api/`          | REST controllers, middleware, routes |
| `src/main/java/.../core/`         | Config, logging, errors, security    |
| `src/main/java/.../db/`           | Cassandra connection, migrations     |
| `src/main/java/.../repositories/` | CQL queries, row mapping             |
| `src/main/java/.../services/`     | Business logic, orchestration        |
| `src/main/java/.../models/`       | Domain entities, DTOs                |
| `src/main/java/.../consumer/`     | Kafka consumer logic                 |
| `src/main/java/.../validation/`   | Input validation                     |
| `src/main/resources/`             | `application.yaml`, CQL migrations   |
| `src/test/java/`                  | Unit and integration tests           |

## 3. Code Organization

### Controller → Service → Repository Pattern

Controllers bind input, delegate to services, write responses. Business logic
lives in services. Repositories own CQL queries.

### Dependency Injection

Spring constructor injection everywhere. Never use field injection (`@Autowired`
on fields) — constructor injection keeps dependencies explicit, final, and
testable. Configuration properties bind to immutable `@ConfigurationProperties`
records.

### Virtual Threads

Services run on Java 21 virtual threads (`spring.threads.virtual.enabled=true`),
so blocking JDBC-style driver calls in consumers and controllers do not require
reactive plumbing. Do not introduce Project Reactor for its own sake; the saga
and consumer logic stays sequential and readable.
