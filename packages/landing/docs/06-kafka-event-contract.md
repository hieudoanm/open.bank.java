# The Kafka event contract

> **The interview question:** "Design the event schema for money movement.
> Then tell me how it evolves when you need to change it — you can't exactly
> redeploy the world atomically."

## The short answer

Events are self-describing, versioned envelopes with time-ordered IDs, and the
schema evolves by explicit versioning — consumers reject what they don't
understand rather than silently misreading it. Ordering comes from the
partition key, correlation from a propagated ID, and poison messages go to a
dead-letter queue instead of blocking the partition.

## The envelope

```json
{
  "eventId": "018e4f8a-...",
  "eventType": "transfer_initiated",
  "eventVersion": 1,
  "transferId": "...",
  "idempotencyKey": "...",
  "correlationId": "...",
  "sourceAccountId": "...",
  "destinationAccountId": "...",
  "amountCents": 10000,
  "currencyCode": "USD",
  "occurredAt": "2025-01-15T10:30:00Z"
}
```

Every field is doing work:

- **eventId — UUID v7.** Time-ordered, so IDs sort approximately by creation
  without coordination. Useful in debugging and in ordering-sensitive
  reconciliations; costs nothing.
- **eventType + eventVersion.** The type says what happened; the version says
  how to read it. These are separate because "what happened" is semantic and
  stable while "how it's encoded" drifts.
- **correlationId.** Born at the API boundary, copied into every derived event
  and every log line. One transfer is traceable across four services with one
  grep. This is not observability garnish — in a distributed saga it's the only
  way to reconstruct causality.
- **idempotencyKey.** Propagated from the API into the event stream so
  consumers can participate in deduplication — see
  [idempotency](./04-idempotency.md).

## Ordering — the partition key is the account

Events are keyed by source account ID. Kafka guarantees order within a
partition, so all events affecting one account are consumed in order — two
debits on the same account can never be processed concurrently by different
consumers, and a debit and its reversal can't be reordered. Per-account
ordering is the strongest guarantee the domain actually needs; global ordering
would be both impossible at scale and unnecessary.

The consequence: consumer parallelism is bounded by partition count, which is
why consumer replicas never exceed it — extra replicas just idle, stealing
resources for nothing.

## Schema evolution

Rules that make change survivable:

1. **Additive changes within a version** — new optional fields don't bump the
   version; old consumers ignore them (the envelope is JSON, not a fixed
   schema).
2. **Semantic changes bump eventVersion** — consumers explicitly reject
   versions they don't understand. Failing loudly beats misreading money.
3. **Consumers deploy before producers** — the new consumer version must
   tolerate both versions before the new producer starts emitting.
4. **No schema registry dependency** — the contract is documentation plus
   version negotiation, deliberately simple for a system this size. The trade
   is discipline for infrastructure.

## Poison messages and the DLQ

A message that can never deserialize is not retried forever — retrying a
permanent failure blocks the partition behind it while producing nothing but
log noise. The flow:

```text
consume → deserialize fails → publish to transfers.dlq + acknowledge original
consume → process fails (retryable, e.g. Cassandra timeout) → backoff retry
        → exhausted retries → transfers.dlq with failure reason
```

The DLQ is an operational surface: alert on arrival rate, inspect manually,
re-drive after fixing the cause. Consumer lag on both topics is a primary
alerting metric — lag is the earliest symptom of nearly everything that can go
wrong in an event-driven system.

## The follow-up questions

**"What happens if events arrive out of order across partitions?"** Cross-
account event ordering is deliberately unspecified — the saga state machine
tolerates it because each state transition is conditional on the persisted
state, not on assumed sequencing. The orchestrator never assumes "the debit
must have completed because I sent it first"; it transitions when the
completion event actually arrives.

**"Why not Avro/Protobuf with a registry?"** Legitimate upgrade path. At this
scale, JSON plus explicit versioning plus the envelope discipline covers the
need without operating a registry. The interface boundary is the contract —
the serialization is replaceable underneath it.

**"Event sourcing?"** This system is event-*driven*, not event-sourced: the
account balance is state, not a fold over events. Event sourcing would make the
event stream the system of record — a defensible design with much stronger
audit properties, at the cost of rebuilding projections for every read and a
far steeper operational curve. Worth naming precisely, because interviewers use
the terms interchangeably and you shouldn't.
