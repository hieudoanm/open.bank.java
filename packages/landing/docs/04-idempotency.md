# Idempotency

> **The interview question:** "Your system uses at-least-once delivery. So
> duplicates happen. Walk me through every place a duplicate can appear and
> what stops it from double-charging someone."

## The short answer

Duplicates are not an edge case — they are the normal operating condition of
any distributed system that retries. The design assumes them everywhere and
handles them with two independent mechanisms: idempotency keys at the API
boundary, and idempotent consumers at the event boundary. Neither depends on
the other; either one failing alone still doesn't charge anyone twice.

## Where duplicates come from

1. **The client retries.** The user's POST timed out. Did the server process
   it? The client cannot know — the failure might be after processing but
   before the response. It retries. Without protection: two transfers.
2. **The gateway retries.** Same logic one hop deeper.
3. **Kafka redelivers.** A consumer processes a message, then crashes *before
   committing the offset*. The broker redelivers. This is not rare — it happens
   on every deploy, every rebalance, every rolling restart.
4. **The orchestrator re-publishes.** Saga recovery replays incomplete steps.

## Mechanism one: the API idempotency key

Every mutating endpoint requires an `Idempotency-Key` header — missing key is
a 400, not a convenience. The key is stored with the transfer record:

- **Same key, same payload** → return the original result. The retry gets its
  answer; no second transfer exists.
- **Same key, *different* payload** → 409 conflict. The client reused a key
  incorrectly; this is a bug surface, not a silent merge.
- **New key** → new operation.

The subtle point: the key is part of the transfer's identity, written in the
same conditional insert that creates the saga. Deduplication isn't a cache
lookup that can race — it's enforced by the same write that performs the work.

## Mechanism two: the idempotent consumer

Every event carries a UUID v7 `eventId`. Consumers record processed IDs:

```text
onMessage(event):
    if alreadyProcessed(event.eventId):
        acknowledge and return        # duplicate — harmless
    apply(event)                      # debit/credit/advance exactly once
    markProcessed(event.eventId)
    acknowledge
```

Ordering is deliberate: mark-processed and apply happen in the same local
transaction boundary before acknowledging. A crash after applying but before
marking means redelivery re-applies — which is why the balance mutations
themselves are *also* conditional or naturally idempotent where possible.
Defense in depth is not redundancy here; it's layering, because no single layer
is perfect.

## The trade-offs

- **Storage cost.** Processed-event IDs and idempotency keys must be retained
  as long as duplicates are possible — in practice a bounded TTL aligned with
  the maximum redelivery window, not forever.
- **Client burden.** Requiring the key pushes work onto API consumers. The
  alternative — server-generated dedup by content hash — fails because two
  legitimately identical transfers (same amount, same recipient, twice on
  purpose) are indistinguishable from a retry.
- **Exactly-once is still a lie.** Nothing here is exactly-once; it's
  at-least-once delivery plus at-most-once *effect*. That distinction is the
  entire point, and it's the answer to the follow-up.

## The follow-up questions

**"Why not enable Kafka exactly-once semantics?"** Kafka EOS covers
produce-process-produce within Kafka's transactional boundary — it doesn't
extend into Cassandra. The moment the consumer's effect is a database write,
EOS can't help you; only idempotent application logic can.

**"What about duplicate *compensation*?"** Same mechanism — the reversal event
is itself idempotency-protected, and the reversal credit is keyed to the
original transfer's ID. A duplicated reversal is a no-op, not a double refund.

**"How is this tested?"** As first-class scenarios, not afterthoughts:
duplicate Kafka delivery, redelivery after consumer crash mid-batch, client
retry storms with the same key, same-key-different-payload conflicts. If a
test suite only exercises the happy path, it isn't testing a payment system —
it's testing a demo. (This one is both, but the tests don't know that.)
