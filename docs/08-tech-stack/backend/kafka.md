# Kafka implementation notes

Kafka connects the Open Bank microservices asynchronously. The local Compose
stack uses a single-node `apache/kafka:3.9.0` broker in KRaft mode. There is no
ZooKeeper service.

## Topics

| Topic | Producer | Consumers | Purpose |
| --- | --- | --- | --- |
| `openbank.users` | `auth` | `accounts` | Provision an account after user registration |
| `openbank.transfer-requests` | `transfer` | `accounts` | Execute a financial transfer |
| `openbank.transfer-settlements` | `accounts` | `transfer`, `transactions` | Publish settlement results and balances |
| `openbank.transfers.dlq` | reserved | reserved | Future dead-letter topic |

Broker auto-creation is disabled in Compose. `kafka-init` creates these topics
with three partitions and replication factor one for local development.

## Event rules

- Events are JSON records defined in `packages/server/common/event/`.
- Event IDs are UUIDs and consumers persist them in `processed_events` tables.
- Consumers must tolerate duplicate delivery.
- Transfer request partitioning uses the source account ID so events for one
  account retain order.
- Producers use `acks=all`.
- Transfer state remains owned by `transfer`; balance mutation remains owned by
  `accounts`; transaction history remains owned by `transactions`.

## Local operations

```bash
docker compose logs kafka
docker compose logs kafka-init
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh \
  --bootstrap-server localhost:9092 --list
```

Production deployments should use managed Kafka or a mature operator, replication
factor three, TLS/SASL, ACLs, schema compatibility rules, and monitored DLQ
reprocessing.
