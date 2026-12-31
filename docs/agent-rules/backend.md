# Backend conventions — Open Bank (Java)

## Structure

Each backend service lives in `packages/server/<service>/` as a Gradle module in
the root Gradle build:

- `common` — shared JWT authentication, error envelope, security defaults, and
  Kafka event contracts.
- `api-gateway` — public HTTP entry point and reverse proxy.
- `auth` — registration, login, refresh-token rotation, and logout.
- `accounts` — account provisioning, balance queries, and balance mutation.
- `transfer` — transfer initiation, idempotency, and transfer status aggregate.
- `transactions` — transaction-history read model.

A service owns its Spring Boot application, Flyway SQL migrations, PostgreSQL
database, repositories, business services, controllers, and Kafka listeners.
Flyway migrations live in `src/main/resources/db/migration/`. Health endpoints
are `GET /healthz` and `GET /readyz` outside `/api/v1`.

Keep controllers thin. Business rules belong in service classes. Never expose
database entities directly as API responses; use explicit DTOs/records. Never
read or write another service's database. Cross-service communication goes
through the gateway, explicit internal service APIs, or Kafka topics:

- `openbank.users`
- `openbank.transfer-requests`
- `openbank.transfer-settlements`
- `openbank.transfers.dlq` (reserved)

## Database rules

1. This repository uses PostgreSQL. Do not reintroduce Cassandra without an
   explicit user request.
2. Each service accesses only its own database: `auth_db`, `account_db`,
   `transfer_db`, or `transaction_db`.
3. Schema changes ship as reviewed, versioned Flyway SQL migrations in the
   owning service.
4. Use Spring Data JPA repositories or parameterised queries. Never interpolate
   user input into SQL.
5. Money is integer minor units (`long` cents), never floating point.
6. Balance mutation belongs only in `accounts`; use pessimistic row locks and a
   database transaction when moving funds.
7. Account balances must never go negative. Enforce this in both domain logic
   and database constraints where practical.
8. Kafka consumers must be idempotent; persist processed event IDs before
   acknowledging side effects as complete.

## API rules

1. Public routes are under `/api/v1` and are proxied by `api-gateway`.
2. Responses use the shared error envelope from `common`.
3. UUIDs identify resources; timestamps are ISO 8601 UTC.
4. Validate and bound every input before processing.
5. Mutating transfer creation requires an `Idempotency-Key` header matching the
   documented key format.
6. Idempotent replay must be evaluated before balance validation so retries do
   not fail merely because the first attempt already changed state.
7. List endpoints use cursor pagination, deterministic ordering, and page size
   limits.
8. Never return stack traces, SQL, credentials, or sensitive data in responses
   or logs.

## Security rules

1. Deny by default. Authenticate before authorising.
2. Use `404` rather than disclosing another user's resource.
3. Never treat possession of an account ID as authorisation.
4. Passwords are hashed with BCrypt before storage.
5. Access tokens are JWTs validated on every protected endpoint.
6. Refresh tokens are stored only as hashes and rotate on use.
7. `/internal/**` endpoints require the shared `X-Internal-Token` service
   credential and must never be exposed publicly without that protection.
8. Keep secrets out of the repository, logs, and frontend bundles. Local
   placeholder secrets are development-only.
9. Every authorisation path needs a negative test when behaviour changes.
