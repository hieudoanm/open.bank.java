# Local Development

## Prerequisites

- Docker with Docker Compose v2
- Java 21 for backend builds outside Docker
- Node.js and pnpm for frontend development outside Docker
- GNU Make (optional convenience commands)

The repository pins Java through `.ovm.toml` and the Gradle wrapper pins the
Gradle distribution. Docker builds do not require a host JDK.

## Repository structure

```text
@open.bank.java/workspace/
├── packages/
│   ├── server/
│   │   ├── common/
│   │   ├── api-gateway/
│   │   ├── auth/
│   │   ├── accounts/
│   │   ├── transfer/
│   │   └── transactions/
│   ├── apps/cross/tauri/       # React + TypeScript frontend
│   └── k8s/                    # Kubernetes Kustomize base
├── infrastructure/postgres/    # database initialization SQL
├── docker-compose.yaml
├── Makefile
└── docs/
```

## Compose topology

`docker compose up --build` starts:

| Compose service | Host port | Purpose |
| --- | ---: | --- |
| `postgres` | 5432 | PostgreSQL 17, initializes one database per service |
| `kafka` | 29092 | single-node KRaft Kafka for local development |
| `kafka-init` | — | one-shot topic creation |
| `api-gateway` | 8080 | public API entry point |
| `auth-service` | 8081 | registration, login, refresh, logout |
| `account-service` | 8082 | account provisioning and balances |
| `transfer-service` | 8083 | transfer aggregate and idempotency |
| `transaction-service` | 8084 | transaction-history read model |
| `frontend` | 3000 | nginx serving the React build and proxying `/api` |

PostgreSQL databases are `auth_db`, `account_db`, `transfer_db`, and
`transaction_db`. Kafka is KRaft-mode; there is no ZooKeeper service. Topics are
created explicitly by `kafka-init` because broker auto-creation is disabled:

- `openbank.users`
- `openbank.transfer-requests`
- `openbank.transfer-settlements`
- `openbank.transfers.dlq`

## Start and stop

```bash
cp .env.example .env       # optional; defaults already work locally
make docker-up              # docker compose up --build
```

For a detached startup:

```bash
docker compose up -d --build
```

Open the frontend at <http://localhost:3000>. The gateway is at
<http://localhost:8080>.

If port 3000 is already used by another project, keep the existing project
running and choose a different host port:

```bash
FRONTEND_PORT=3001 docker compose up -d --build
```

Then open <http://localhost:3001>. The nginx frontend proxies `/api` to the
gateway, so the browser does not need a separate API origin.

Stop the stack without deleting data:

```bash
make docker-down
```

## Local configuration

`.env.example` documents local overrides. Important values:

- `JWT_SECRET` — development-only symmetric secret shared by backend services
- `INTERNAL_SERVICE_TOKEN` — development-only service-to-service credential
- `FRONTEND_PORT` — host port for nginx, default `3000`
- `CORS_ALLOWED_ORIGINS` — browser origins accepted by the backend
- `INITIAL_BALANCE_CENTS` and `CURRENCY_CODE` — demo account provisioning values

The committed values are placeholders for local development only. Do not use
them outside a disposable local environment.

## Backend and frontend development

```bash
./gradlew verify
pnpm -C packages/apps/cross/tauri install
pnpm -C packages/apps/cross/tauri dev
```

The Vite dev server runs on port 1420 and proxies `/api` to
`http://localhost:8080`. Frontend validation:

```bash
pnpm -C packages/apps/cross/tauri typecheck
pnpm -C packages/apps/cross/tauri lint
pnpm -C packages/apps/cross/tauri test
pnpm -C packages/apps/cross/tauri build
```

## Smoke test

After the containers are healthy:

```bash
curl http://localhost:8080/healthz
curl -X POST http://localhost:8080/api/v1/register \
  -H 'Content-Type: application/json' \
  -d '{"email":"alice@example.com","password":"correct horse battery staple"}'
```

Register a second user, copy one account ID, then create a transfer through
`POST /api/v1/transfers` with a unique `Idempotency-Key`. Account provisioning
and transfer settlement are asynchronous Kafka flows, so new balances and
transaction history can take a moment to appear.

## Troubleshooting

- `docker compose ps` — container state and published ports
- `docker compose logs -f api-gateway` — gateway logs
- `docker compose logs -f auth-service account-service transfer-service transaction-service` — backend logs
- `docker compose logs kafka-init` — topic creation output
- `docker compose config` — validate the rendered Compose file

If a service repeatedly fails during Flyway migration or schema validation,
inspect its logs first. Local PostgreSQL data is stored in the Compose named
volume `postgres-data`; recreating that volume destroys all local demo data and
should only be done deliberately.
