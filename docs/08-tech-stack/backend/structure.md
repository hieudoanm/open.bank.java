# Open Bank — Backend Project Structure

_Backend · part of the [Open Bank tech stack](../../08-tech-stack.md) decision
record · see the [backend index](./README.md)._

## 1. Multi-Project Build

All services live in `packages/server/` in one Gradle multi-project build,
sharing version catalogs and convention plugins but publishing independent
artifacts:

```text
packages/server/
├── api-gateway/               # routing, auth verification, rate limiting
├── auth/                      # Auth Service — registration, login, token issuance
├── accounts/                  # Account Service — balances, account lifecycle
├── transfer/                  # Transfer Service — saga orchestrator
└── transactions/              # Transaction Service — read model, history
```

Each service is independently deployable with its own entry point, Cassandra
keyspace, migrations, and Dockerfile. No service reads or writes another
service's keyspace.

## 2. Service Layout

```text
packages/server/transfer/
├── build.gradle
├── Dockerfile
└── src/
    ├── main/
    │   ├── java/com/openbank/transfer/
    │   │   ├── TransferApplication.java   # entry point
    │   │   ├── api/                       # controllers, filters, routes
    │   │   ├── core/                      # config, logging, errors, security
    │   │   ├── db/                        # Cassandra session, migrations
    │   │   ├── repositories/              # CQL queries, row mapping
    │   │   ├── services/                  # business logic, saga orchestration
    │   │   ├── models/                    # domain entities, DTO records
    │   │   ├── consumer/                  # Kafka consumer logic
    │   │   └── validation/                # input validation
    │   └── resources/
    │       ├── application.yaml
    │       └── db/migration/              # ordered CQL migration files
    └── test/java/com/openbank/transfer/   # mirrors main layout
```

## 3. Dependency Rules

1. `api` depends on `services`; `services` depends on `repositories`; never the
   reverse.
2. `models` is dependency-free: no Spring, no driver types in domain entities.
3. Cross-service interaction goes through the API gateway, explicit service
   APIs, and Kafka — never through shared databases or shared code modules.
4. Shared kernel is limited to the error envelope shape and event contract; each
   service re-implements it locally (no shared library dependency that couples
   releases).

## 4. Dependency Injection

Constructor injection with `final` fields. Beans are singletons by default;
request-scoped state lives in method parameters, never in fields.
