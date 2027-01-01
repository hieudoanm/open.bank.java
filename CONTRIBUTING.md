# Contributing to @open.bank.java/workspace

Thanks for contributing to @open.bank.java/workspace, an event-driven banking microservices
demonstration: Java services plus a React frontend, with normative specs in
`docs/`.

## Repository layout

- `packages/server/` — Java microservices, one Gradle project each
  (multi-project build).
- `packages/apps/cross/tauri/` — the React client in a Tauri shell;
  `packages/landing/` — the landing site (pnpm workspace).
- `docs/` — requirements, features, data model, API spec, UI/UX, tech stack,
  testing, and deployment docs.
- `docker-compose.yaml` — local topology.

See [AGENTS.md](AGENTS.md) for contributor conventions.

## Setup

```bash
git clone https://github.com/hieudoanm/@open.bank.java/workspace.git
cd @open.bank.java/workspace
docker compose up
```

Or run services individually — see `make help` for targets (`build`, `test`,
`lint`, `compose-up`).

## Checks

```bash
make lint
make test
```

- `pnpm exec lint-staged` runs on pre-commit (prettier); commitlint enforces
  Conventional Commits on commit-msg.
- Backend: `./gradlew spotlessCheck build test` inside `packages/server/` —
  formatting is google-java-format via Spotless; tests are JUnit 5 + AssertJ
  with Testcontainers for Cassandra/Kafka.
- Never weaken a check to make CI pass.

## Conventions

- `docs/` is normative — read it before implementing; when code and docs
  disagree, resolve explicitly rather than silently choosing.
- Backend rules: [`docs/agent-rules/backend.md`](docs/agent-rules/backend.md).
- Financial integrity, testing, delivery rules:
  [`docs/agent-rules/rules.md`](docs/agent-rules/rules.md).
- Amounts are integer minor units; balance updates use lightweight transactions;
  mutating operations enforce idempotency keys.
