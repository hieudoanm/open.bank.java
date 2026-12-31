# Cassandra data modeling

> **The interview question:** "Why Cassandra for a bank? Everyone knows money
> belongs in Postgres. And once you've chosen it — how do you model financial
> data in a database with no joins and no multi-row transactions?"

## The short answer

Cassandra fits because the workload is write-heavy, append-mostly, and shaped
around a small number of known queries — and because its lightweight
transactions happen to be exactly the primitive balance correctness needs.
Data modeling is query-first: you enumerate every query the application makes,
then design one table per query. Normalization is not a goal; it's an
anti-pattern here.

## The mechanics — query-first design

The discipline: **write down the queries before the tables.** For the accounts
service, the complete query list is short:

```text
Q1: get account by id                     → accounts table
Q2: get accounts for a user               → accounts_by_user table
Q3: conditional debit/credit              → accounts table (LWT)
```

Three queries, two tables. `accounts_by_user` duplicates data from `accounts` —
deliberately. In Cassandra you don't join at read time; you pay the cost at
write time by writing to both tables. Reads stay single-partition, fast, and
predictable.

The transactions service is the purer case:

```text
transactions_by_account:
  PARTITION KEY (account_id)
  CLUSTERING KEY (created_at DESC, transaction_id)
```

One partition per account, entries clustered by time descending — the ledger
is stored in exactly the order it's displayed. Pagination is the driver's
native paging state over the clustering key: cursor-based, stable, O(page)
regardless of depth. There is no `OFFSET` because the storage layout *is* the
query result.

## Keyspace per service

Each service owns one keyspace and only holds credentials for it. This isn't
just hygiene — it's what makes the microservice boundary physically real
rather than conventional. Cross-service "joins" are impossible at the driver
level, which means data integration happens exactly one way: through
[events](./06-kafka-event-contract.md). The transactions service learns about a
transfer by consuming events and building its own read model — never by
reading the accounts tables.

## What you give up

1. **Ad-hoc queries.** "How many users transferred more than $500 last week?"
   is not answerable from these tables. That question needs a different data
   model — an analytics pipeline, a search index — which is a deliberate
   consequence of optimizing for the transactional path.
2. **Multi-row atomicity.** No transaction spans two partitions, let alone two
   keyspaces. Hence the [saga](./02-transfer-saga.md) and the
   [LWT design](./03-never-negative-balances.md) — the system is architected
   around this limitation rather than in denial of it.
3. **Schema evolution discipline.** You can't `ALTER` your way out of a bad
   partition key. Data model mistakes mean migrating to new tables and
   backfilling. The cost of getting query-first design wrong is high — which is
   why the queries are enumerated in `docs/05-data-model.md` before any table
   exists.
4. **Repairs at write time.** If `accounts_by_user` write fails after
   `accounts` succeeds, the views diverge. The system handles this through
   event replay — the read-side tables are rebuildable from the event stream,
   which is the real reason denormalization is safe here.

## The follow-up questions

**"When does Postgres win?"** When queries are unknown or changing, when
entities genuinely relate in many-to-many ways, when the team is small and
operational simplicity dominates — which is most projects, most of the time.
The honest answer: Cassandra is the right tool for a narrow class of workloads,
and this workload was chosen partly because it's in that class.

**"How do you pick partition keys?"** Cardinality and access pattern together:
`account_id` gives unbounded cardinality, bounded partition size (one
account's ledger grows linearly but slowly), and aligns the partition with the
consistency boundary the LWT needs. A bad partition key — say, `currency` —
would create hot partitions and defeat everything downstream.

**"Tombstones?"** The ledger is append-only — nothing is ever deleted — so the
classic Cassandra tombstone pathology doesn't apply to the hot path. Deletes
exist only in session/token data, which is TTL-expired rather than manually
deleted where possible.
