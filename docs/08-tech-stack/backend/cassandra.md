# Cassandra — superseded design note

Cassandra is **not used** by the current `@open.bank.java/workspace` implementation.

This document originally belonged to an inherited Cassandra-oriented design
workspace. The user-directed implementation decision for this repository is
PostgreSQL: one independent database per microservice, accessed through Spring
Data JPA and migrated with Flyway.

Current persistence rules:

- `auth` owns `auth_db`
- `accounts` owns `account_db`
- `transfer` owns `transfer_db`
- `transactions` owns `transaction_db`
- services never read or write another service's database
- schema changes live in `packages/server/<service>/src/main/resources/db/migration/`

See [`../../agent-rules/backend.md`](../../agent-rules/backend.md) and the root
`AGENTS.md` for current implementation rules. Do not reintroduce Cassandra
without an explicit user request.
