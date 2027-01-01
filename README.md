# @open.bank.java/workspace

Open Bank (Java) is a full-stack banking portfolio demo with synthetic data and
no real money movement. It implements registration, authentication, balance
inquiry, fund transfers, and transaction history as event-driven Java
microservices.

## Stack

- Java 21, Spring Boot 3.5, Spring MVC, Spring Security, Spring Data JPA
- PostgreSQL with one independent database per service
- Apache Kafka for user provisioning and transfer events
- React 19, TypeScript, Vite, TanStack Query, Tailwind CSS
- Docker Compose for the local topology
- Kubernetes/Kustomize manifests in `packages/k8s/`

> Implementation note: parts of `docs/` were inherited from the original design
> workspace and still discuss Cassandra. The explicit implementation decision
> for this repository is PostgreSQL, requested for the Java version. `AGENTS.md`
> is the current implementation-facing source of truth when those older notes
> conflict.

## Services

| Service | Port | PostgreSQL database | Responsibility |
| --- | ---: | --- | --- |
| `api-gateway` | 8080 | — | JWT validation, routing, CORS |
| `auth` | 8081 | `auth_db` | Registration, login, refresh-token rotation, logout |
| `accounts` | 8082 | `account_db` | Account provisioning and balance mutations |
| `transfer` | 8083 | `transfer_db` | Transfer initiation, idempotency, status aggregate |
| `transactions` | 8084 | `transaction_db` | Transaction-history read model |

Kafka topics:

- `openbank.users` — auth publishes user/account provisioning events
- `openbank.transfer-requests` — transfer service publishes execution requests
- `openbank.transfer-settlements` — accounts publishes settlement results consumed
  by transfer and transactions
- `openbank.transfers.dlq` — reserved dead-letter topic

Internal service-to-service endpoints under `/internal/**` require the shared
`X-Internal-Token` credential. The compose and Kubernetes placeholders are for
local demos only.

## API surface

All application endpoints are under `/api/v1` through the gateway.

- `POST /register`
- `POST /login`
- `POST /refresh`
- `POST /logout`
- `GET /accounts/{accountId}/balance`
- `POST /transfers` with `Idempotency-Key`
- `GET /transfers/{transferId}`
- `GET /accounts/{accountId}/transactions?cursor=&limit=`

Amounts are integer cents. Transfer responses are accepted asynchronously and
move through `pending`/`processing` to `completed` or `failed` as Kafka events
are processed.

## Local development

```bash
cp .env.example .env   # optional; compose has development defaults
make docker-up          # build and start the full stack
```

Open the React app at <http://localhost:3000>. The gateway is at
<http://localhost:8080>. If port 3000 is already occupied, use
`FRONTEND_PORT=3001 docker compose up -d --build` and open
<http://localhost:3001> instead.

Useful commands:

```bash
make docker-down
make infra
make build
make test
```

To exercise a transfer, register two users in separate browser sessions, copy
one user's account ID, and send a transfer from the other account. Balances and
transaction history update asynchronously through Kafka.

## Backend verification

```bash
./gradlew verify
```

This builds all five microservices and runs backend tests.

## Frontend verification

```bash
cd packages/apps/cross/tauri
pnpm typecheck
pnpm lint
pnpm test
pnpm build
```

## Kubernetes

```bash
kubectl kustomize packages/k8s/
kubectl apply -k packages/k8s/
```

The bundled PostgreSQL and Kafka workloads are single-node demo deployments for
local clusters. For production, use managed PostgreSQL/Kafka services, a real
secret manager, immutable image tags or digests, TLS, network policies, and a
proper backup/restore plan.

## Repository layout

```text
packages/server/common       shared JWT/security/error/event contracts
packages/server/api-gateway  API gateway
packages/server/auth         auth microservice
packages/server/accounts     accounts microservice
packages/server/transfer     transfer microservice
packages/server/transactions transactions microservice
packages/apps/cross/tauri    React frontend
infrastructure/postgres      local database initialization
packages/k8s                Kubernetes Kustomize base
```
