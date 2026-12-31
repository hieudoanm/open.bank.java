# Frontend, integrity, testing & delivery rules — Open Bank (Java)

## Frontend conventions

1. Strict TypeScript, no `any`.
2. Design tokens from `docs/07-ui-ux-design.md`; avoid scattered arbitrary
   values.
3. Every data screen implements loading, empty, validation-error,
   permission-error, network-error, and unexpected-error states.
4. Never show success before the server confirms it.
5. Access the API through TanStack Query; never call the backend from the
   browser with raw secrets.
6. Hide unavailable actions for usability, but treat the server as the only
   authority.

## Financial integrity rules

1. All financial amounts are stored as integer minor units (cents).
2. Financial operations must not run in the frontend or API gateway.
3. Balance updates are performed transactionally by the accounts service using
   pessimistic row locks in PostgreSQL.
4. Transfers are processed asynchronously through Kafka with idempotent
   consumers.
5. Idempotency keys are tracked for mutating transfer operations.
6. Every completed balance change has corresponding transaction-history entries
   in the transactions read model.
7. Account balances must never go negative.

## Testing conventions

1. Tests assert observable behaviour, not internal implementation details.
2. Add unit tests alongside business-rule changes.
3. Account isolation and authorisation are always tested negatively.
4. Consumer tests assume duplicate message delivery and idempotency.
5. Integration tests should use real PostgreSQL/Kafka when those services are
   available; do not silently skip required coverage.
6. Fixtures are synthetic and deterministic. Never commit real financial data.
7. Frontend validation is `tsc --noEmit`, ESLint, Vitest, and production build.
8. Backend validation is `./gradlew verify` from the repository root.

## Delivery rules

1. Keep every commit runnable.
2. Add tests alongside the behaviour they protect.
3. Update documentation when behaviour or scope changes.
4. Do not commit generated data, credentials, or build artifacts.
5. Do not claim a feature that is not implemented and tested.
6. Do not process real money or personally identifiable information.
7. Do not claim compliance with banking regulations or certifications without
   independently establishing requirements and evidence.
