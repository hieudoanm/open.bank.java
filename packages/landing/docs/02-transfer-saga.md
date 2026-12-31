# The transfer saga

> **The interview question:** "Walk me through exactly what happens when a
> user transfers $100 — every step, every failure mode, every retry."

## The short answer

The transfer is a saga: a sequence of local transactions coordinated by events,
where each step either succeeds or triggers compensating actions in reverse
order. The orchestrator persists its state machine *before* publishing
anything, so a crash anywhere — orchestrator, consumer, broker — leaves the
system recoverable rather than inconsistent.

## The mechanics — step by step

```text
1. POST /v1/transfers (Idempotency-Key: k)
   └─▶ transfer service: validate, persist saga row (state=INITIATED)
       publish transfer_initiated ──▶ Kafka "transfers" topic
       return 202 Accepted

2. account consumer reads command
   └─▶ DEBIT source: UPDATE ... IF balance_cents >= ?  (LWT)
       ├─ applied ──▶ publish account.debit.completed
       └─ rejected ──▶ publish account.debit.failed

3a. debit completed ──▶ orchestrator advances (state=DEBITED)
    └─▶ CREDIT destination
        ├─ applied ──▶ account.credit.completed ──▶ state=COMPLETED
        └─ failed ──▶ compensation path (below)

3b. debit failed ──▶ state=FAILED, no compensation needed
    (nothing was ever debited — this is why debit goes first)
```

Ordering matters: **the conditional, fallible step goes first**. The debit can
fail for business reasons (insufficient funds); the credit cannot — crediting
never violates an invariant. If steps were reversed, a failed credit after a
successful debit would need compensation in the common path instead of the
rare one.

## Compensation — the path everyone forgets

If the credit fails after the debit succeeded (the destination account was
closed between validation and execution, say), the saga can't simply fail —
the money is already gone from the source. Compensation runs in reverse:

```text
credit failed ──▶ publish compensating debit reversal
                └─▶ credit the source back (unconditional — it must succeed)
                    └─▶ state=COMPENSATED, user sees FAILED
```

The reversal is unconditional because it's restoring a state the system itself
destroyed. If the reversal *also* fails, the saga stays in a compensating state
and retries forever — with an alert, because this is now an operator problem,
not a user-facing one. Money cannot be lost in the state machine: every state
has exactly one successor.

## Crash recovery

The critical property: **state is persisted before events are published** at
every transition. If the orchestrator crashes after debiting but before
recording the debit, redelivery of the debit-completed event reconciles it.
Consumers are idempotent ([deep dive](./04-idempotency.md)), so redelivery is
safe at every point. The saga doesn't need exactly-once delivery — it needs
*any* delivery guarantee plus idempotence, which is exactly what Kafka plus
this design provides.

## The trade-offs

- **Eventual consistency window.** Between debit and credit, money is
  nowhere — it has left the source and not yet arrived. The window is normally
  milliseconds, but it exists, and the UI must represent "pending" honestly
  rather than pretending transfers are atomic.
- **Complexity budget.** This is dramatically more machinery than a database
  transaction. It's justified because the services *can't* share a transaction
  — see [why microservices](./01-microservices-decomposition.md) — not because
  sagas are inherently desirable.
- **Compensation is not rollback.** A compensated transfer is visible in the
  ledger as a debit *and a reversal* — the audit trail preserves what actually
  happened. Sagas don't erase history; they append corrections.

## The follow-up questions

**"Why not two-phase commit?"** 2PC requires a coordinator holding locks across
services, couples availability to the slowest participant, and most brokers and
Cassandra don't support it anyway. The saga trades atomicity for availability —
deliberately.

**"What if the orchestrator lies or is buggy?"** The accounts service is the
system of record — the invariant "balance never negative" is enforced by the
LWT regardless of what the orchestrator asks for. Orchestration can be wrong
about *workflow*; it cannot be wrong about *money*.
