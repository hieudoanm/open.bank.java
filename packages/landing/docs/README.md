# Open Bank — Interview Deep Dives

This documentation is written as **interview preparation**: each document takes
one aspect of the system and goes deep — the question an interviewer asks, the
short answer, the mechanics, the trade-offs, and the follow-ups that separate
senior answers from junior ones.

Every answer is grounded in the actual implementation in this repository, not
in theory. Where the docs and the code disagree, the code is right and the doc
is a bug — report it.

## The deep dives

1. [Why microservices?](./01-microservices-decomposition.md) — decomposition along transactional boundaries, and what it costs
2. [The transfer saga](./02-transfer-saga.md) — distributed money movement without distributed transactions
3. [Never negative balances](./03-never-negative-balances.md) — Cassandra lightweight transactions as a correctness primitive
4. [Idempotency](./04-idempotency.md) — why duplicates are the normal case, and the two independent mechanisms that survive them
5. [Cassandra data modeling](./05-cassandra-data-modeling.md) — query-first design, keyspace-per-service, and what you give up
6. [The Kafka event contract](./06-kafka-event-contract.md) — versioning, ordering, correlation, and poison messages
7. [The security model](./07-security-model.md) — RS256, refresh rotation, Argon2id, and why 404 beats 403
8. [API design decisions](./08-api-design.md) — cursor pagination, the error envelope, and the idempotency-key requirement

## How to use these

Read the short answer first — that's the 30-second version you give in the
room. The mechanics sections are what you whiteboard when the interviewer says
"walk me through it." The trade-offs are what you volunteer before they ask,
because senior engineers know what they gave up.
