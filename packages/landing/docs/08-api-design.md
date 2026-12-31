# API design decisions

> **The interview question:** "Critique your own API. Why cursor pagination?
> Why this error shape? Why force clients to generate idempotency keys? What
> would you change?"

## The short answer

Every choice follows from the storage layer and the failure modes of networks:
cursor pagination because Cassandra is cursor-native and offsets are lies under
concurrent writes; a single error envelope because clients need one stable
parsing path across five services; mandatory idempotency keys because retries
are indistinguishable from intent without them.

## Cursor pagination — offsets are lies

```text
GET /v1/transactions?cursor=eyJ...&limit=50
→ { "items": [...], "nextCursor": "eyJ..." | null }
```

**Why not `?page=3`:** offset pagination scans and discards — O(offset) cost
that degrades with depth — and it's *unstable*: a transaction inserted while
the user pages forward shifts every subsequent page, producing duplicates and
gaps. Ledgers are high-insert tables; the instability isn't theoretical.

**Why cursors work here:** the ledger is stored clustered by `(created_at DESC,
transaction_id)` — see [data modeling](./05-cassandra-data-modeling.md) — so a
cursor is a direct seek into the clustering order. O(page) at any depth,
stable under concurrent inserts because the position is a value, not a count.
Cassandra's paging state *is* a cursor natively; this design costs nothing and
buys correctness.

**The price:** no random access — you can't jump to page 47. For a ledger,
nobody legitimately does that; they scroll. UI constraints follow API reality
here, and that's the right direction.

## The error envelope — one shape across five services

```json
{
  "error": {
    "code": "INSUFFICIENT_FUNDS",
    "message": "The source account does not have enough funds for this transfer.",
    "requestId": "0f8fad5b-..."
  }
}
```

Three fields, each load-bearing:

- **`code`** — machine-readable, stable, documented. Clients branch on codes,
  never on message text. Codes are the API contract; messages are for humans.
- **`message`** — human-readable, never leaks internals (no CQL, no stack
  traces, no service names).
- **`requestId`** — correlates with server logs. When a user reports "it
  failed," support asks for nothing else. In a microservice system this is not
  a nicety — it's the difference between minutes and days in debugging.

The uniformity is the point: a client of five services writes one error parser,
one logging path, one retry-classification table (`4xx` don't retry, `429`
back off, `5xx` retry with jitter).

## Mandatory idempotency keys

Covered deeply in [its own deep dive](./04-idempotency.md) — the API-design
angle is that *the key is part of the operation's identity*, not metadata.
Making it required rather than optional is a deliberate hostility toward
clients, justified because every client of a payments API is eventually a
retrying client, and optional correctness features are never implemented until
after the first double-charge incident.

## What would I change?

The honest critique the question asks for:

1. **Versioning in the path** (`/v1/`) is coarse — it versions the entire API
   atomically when real evolution is per-resource. Fine at this scale, worth
   revisiting if v2 ever genuinely diverges.
2. **`202 Accepted` for transfers** correctly represents the async reality,
   but clients then need a polling or websocket path for status — the current
   design polls, which is simple but laggy. Server-sent events for saga status
   would be the upgrade.
3. **No bulkhead differentiation on read vs write rate limits** — a read-heavy
   analytics-ish client can starve itself of write budget. Minor at this
   scale; real systems separate them.

## The follow-up questions

**"REST vs GraphQL vs RPC for this?"** The API is small, write-oriented, and
contract-fixed — exactly where REST resources fit. GraphQL earns its complexity
when clients genuinely need compositional reads across many entities; a
five-endpoint banking API is not that.

**"Why not return the transfer synchronously?"** Because it isn't synchronous.
Returning a fake synchronous success while work continues in the background is
the design lie that produces "money left but never arrived" support tickets.
The async shape is the honest API — the latency of truth is preferable to the
comfort of fiction.
