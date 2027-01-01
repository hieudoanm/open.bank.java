# AGENTS.md — @open.bank.java/workspace

Open Bank (Java) is a full-stack banking portfolio demo using synthetic data.
The implementation is an event-driven Java/Spring Boot microservices system with
a React/TypeScript frontend, PostgreSQL persistence, Kafka messaging, Docker
Compose for local development, and Kubernetes manifests for deployment.

The documents in `docs/` were inherited from the original design workspace and
still contain Cassandra-oriented design discussion. Where those documents and
this implementation differ, the user-directed implementation decision is
explicit: **this repository uses PostgreSQL**, with one independent database per
microservice. Do not reintroduce Cassandra without an explicit user request.

## Structure

```text
@open.bank.java/workspace/
├── packages/
│   ├── server/
│   │   ├── common/          # Shared JWT/security/error/event contracts
│   │   ├── api-gateway/     # HTTP entry point and service proxy
│   │   ├── auth/            # Registration, login, refresh, logout
│   │   ├── accounts/        # Account provisioning and balances
│   │   ├── transfer/        # Transfer initiation/status aggregate
│   │   └── transactions/    # Transaction-history read model
│   ├── apps/cross/tauri/    # React + TypeScript frontend
│   ├── landing/             # Static landing package
│   └── k8s/                 # Kustomize Kubernetes base
├── infrastructure/postgres/ # Local PostgreSQL database initialization
├── docker-compose.yaml      # Local PostgreSQL + Kafka + services + frontend
└── Makefile
```

Each microservice owns a separate PostgreSQL database (`auth_db`, `account_db`,
`transfer_db`, `transaction_db`). Services must not read or write another
service's database. Cross-service communication uses the API gateway, explicit
internal service APIs, or Kafka topics:

- `openbank.users` — user/account provisioning events
- `openbank.transfer-requests` — transfer execution requests
- `openbank.transfer-settlements` — transfer settlement/read-model events
- `openbank.transfers.dlq` — reserved dead-letter topic

## Commands

```bash
./gradlew verify                              # build and test all Java services
pnpm -C packages/apps/cross/tauri typecheck   # frontend typecheck
pnpm -C packages/apps/cross/tauri lint        # frontend lint
pnpm -C packages/apps/cross/tauri test        # frontend unit tests
pnpm -C packages/apps/cross/tauri build       # frontend production build
make docker-up                                # full local stack
make docker-down                              # stop local stack
kubectl kustomize packages/k8s/               # render Kubernetes manifests
```

## Conventions

- Java 21, Spring Boot 3.5, Spring MVC, Spring Security, Spring Data JPA,
  Flyway, Spring Kafka, PostgreSQL.
- Money is integer minor units (`long` cents), never floating point.
- Mutating transfer API calls require an `Idempotency-Key` header.
- Kafka consumers must be idempotent; persist processed event IDs.
- Financial balance mutation belongs in the accounts service. The transfer
  service owns transfer state but never directly mutates balances.
- Keep controllers thin; business logic belongs in services.
- Never commit real secrets. `.env.example` values are local development
  placeholders only.
- Do not weaken tests, type checks, lint, or security controls to make CI pass.

## Validation

Before considering backend work complete, run `./gradlew verify`. Before
considering frontend work complete, run `pnpm -C packages/apps/cross/tauri
typecheck`, `lint`, `test`, and `build`. Validate deployment assets with
`docker compose config` and `kubectl kustomize packages/k8s/`.
