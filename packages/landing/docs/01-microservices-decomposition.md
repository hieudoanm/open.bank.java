# Why microservices?

> **The interview question:** "You built a banking demo as five microservices.
> For a portfolio project, a modular monolith would be simpler. Defend the
> decomposition — or admit it's resume-driven over-engineering."

## The short answer

The domain decomposes along genuine transactional boundaries, and the
interesting problems of this system — saga orchestration, idempotent
consumers, linearizable balance updates — only become *visible* when those
boundaries are real. A monolith can implement the same logic, but it can't
demonstrate the same reasoning: every hard problem could be silently solved by
a shared database transaction, and you'd never know whether the design
actually survives distribution.

## The mechanics

Five services, each owning exactly one Cassandra keyspace:

| Service          | Boundary justification                                                   |
| ---------------- | ------------------------------------------------------------------------ |
| **api-gateway**  | Edge concerns: JWT verification, rate limiting, routing. Scales with traffic, not data. |
| **auth**         | Credentials and token lifecycle. Highest security blast radius; smallest data set. |
| **accounts**     | The system of record for balances. Strongest consistency requirements.   |
| **transfer**     | Orchestration only — the saga state machine. No balances, no credentials. |
| **transactions** | The read model. Append-mostly, query-optimized, eventually consistent is fine. |

The boundaries are not arbitrary — they're drawn where the *consistency
requirements* change. The accounts service needs linearizable conditional
updates. The transactions service needs nothing of the sort; it's a read model
that can lag. The transfer service is pure orchestration state. Putting all
three in one database doesn't just couple the code — it forces one consistency
model onto data that wants three different ones.

## The rules that make it real

- **No service reads or writes another service's keyspace.** Not "shouldn't" —
  architecturally can't, because each service only has credentials for its own.
- **No shared library.** The error envelope and event schema are small enough
  to implement locally. A shared kernel jar couples releases — the classic
  distributed monolith trap.
- **Cross-service interaction is exactly three shapes**: the gateway routes,
  explicit service-to-service APIs, or Kafka events. There is no fourth
  channel — no shared cache, no database foreign keys, no filesystem.

## The trade-offs — what you give up

This is the part the interviewer is listening for:

1. **Operational cost.** Five services means five deployables, five health
   surfaces, distributed tracing as a requirement rather than a luxury. For a
   real small team, this is often the wrong trade.
2. **No cross-service transactions.** You can't `BEGIN; debit; credit;
   COMMIT;` — that's the entire reason the [saga](./02-transfer-saga.md)
   exists. You've traded a solved problem (ACID) for an interesting one
   (distributed consistency).
3. **Distributed debugging.** One user action spans four services. Without the
   correlation ID discipline, production incidents become archaeology.

## The follow-up questions

**"When would the monolith win?"** Almost always, at this scale. Microservices
are an organizational scaling tool first and a technical one second. The honest
answer: this is a learning artifact — the decomposition exists to make the
distributed-systems problems real, not because five services are the right
answer for a bank of this size.

**"How do you decide where a boundary goes?"** Follow the transactional
boundaries, not the nouns. A service boundary belongs where you can no longer
afford atomicity — or where atomicity across the boundary was never a real
requirement. If two pieces of data must be consistent *immediately and
always*, they belong behind the same boundary.
