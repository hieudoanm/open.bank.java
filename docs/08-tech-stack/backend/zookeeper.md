# ZooKeeper — not used

ZooKeeper is **not used** by the current `@open.bank.java/workspace` implementation.

The local and Kubernetes demo Kafka deployments run Apache Kafka in KRaft mode.
Broker metadata is stored by the Kafka controller itself, so there is no
`zookeeper` service in `docker-compose.yaml` or `packages/k8s/`.

This file remains only to make the superseded inherited design explicit. See
[`kafka.md`](./kafka.md) for the current Kafka topics and operating rules.
