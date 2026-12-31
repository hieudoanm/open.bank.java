# Never negative balances

> **The interview question:** "Two transfers hit the same account
> simultaneously, each for more than half the balance. Walk me through exactly
> why the account can't go negative."

## The short answer

The insufficient-funds check and the debit are one atomic operation — a
Cassandra lightweight transaction — not a read followed by a write. There is
no window in which two concurrent debits can both observe sufficient funds.

## The mechanics

```sql
UPDATE accounts
SET balance_cents = balance_cents - ?, updated_at = toTimestamp(now())
WHERE account_id = ?
IF balance_cents >= ?
```

The `IF` clause makes this a lightweight transaction (LWT). Cassandra runs it
through the paxos consensus protocol on the partition's replicas:

1. **Prepare/promise** — replicas agree on the ballot, fencing off competing
   writers.
2. **Read** — the current value is read consistently as part of the consensus
   round, not from a potentially stale replica.
3. **Propose/accept** — the conditional mutation is applied only if the
   condition held *in the consensus round itself*.
4. **Commit** — the result returns `[applied] = true|false`.

Two concurrent debits serialize through paxos. One wins the ballot; the other
re-evaluates its `IF` condition against the *updated* balance and fails with
`[applied] = false`. The application maps that to `INSUFFICIENT_FUNDS` — it
never sees a negative number because the negative number never existed, not
even transiently.

## Why the alternatives are worse here

**Read-check-write in application code:**

```text
balance := SELECT ...          -- reads 10000
if balance >= amount {         -- passes (amount 8000)
    UPDATE ... balance - 8000  -- concurrent debit of 5000 already applied
}                              -- balance is now -3000
```

This is the classic time-of-check-time-of-use race. No amount of care in the
application fixes it — the check and the write are two separate round trips
with an unbounded gap.

**`SELECT ... FOR UPDATE` in a relational database** does solve it — but at the
cost of row locks held across a network round trip, lock contention under hot
accounts, and deadlock surface area. It also couples correctness to every
writer using the lock protocol correctly; one raw `UPDATE` bypasses it.

**Application-level mutexes** don't survive horizontal scaling — two instances
of the accounts service don't share memory.

## What it costs

LWT is expensive: four round trips of consensus instead of one write. The
design accepts this because:

- Balance mutations are low-frequency relative to reads (balance inquiry is a
  plain, cheap read at quorum).
- The partitions are per-account, so contention is bounded by per-account
  concurrency — exactly where the correctness requirement lives.
- The alternative (wrong money) is not a trade-off, it's a defect.

## The follow-up questions

**"Paxos per partition — what about transfers, which touch two accounts?"**
Exactly right: LWT protects *one partition*. A transfer is two partitions, and
no atomic conditional update spans them — that's why the [saga](./02-transfer-saga.md)
exists. The layering is deliberate: LWT gives per-account invariants, the saga
gives cross-account workflow, and neither pretends to do the other's job.

**"What consistency level do the reads use?"** Quorum for balance reads in the
mutation path; the read model (transaction history) can tolerate eventual
consistency because it's not a correctness surface — it's a display surface.

**"Could you use Cassandra batch for debit+credit?"** Logged batches don't
provide isolation — they're a write-optimization, not a transaction — and
conditional batches across partitions are exactly the anti-pattern Cassandra
documentation warns against. Batches solve atomicity of *writes*, not
conditional correctness.
