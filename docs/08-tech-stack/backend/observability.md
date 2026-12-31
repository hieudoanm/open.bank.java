# Open Bank — Go Best Practices — Observability

_Part of [go.md](./go.md)._

## Purpose

Defines structured logging, metrics collection, tracing, and alerting patterns
for all Open Bank backend services. Observability is required for diagnosing
cross-service flows in a distributed microservices architecture.

## Structured Logging

Open Bank uses `log/slog` (Java 21+) with JSON output for structured logging.

```java
// core/logging — structured JSON via Logback + logstash encoder
// logback-spring.xml:
//   <encoder class="net.logstash.logback.encoder.LogstashEncoder"/>
// MDC carries correlationId/requestId on every log line automatically.
```

### Usage with correlation IDs

```java
log.info("transfer initiated transferId={} amountCents={} correlationId={}",
    transferId, amountCents, correlationId);
// correlationId enters MDC in a OncePerRequestFilter; Kafka listeners copy it
// from the event envelope into MDC before processing.
```

### Logging rules

- **All logs are structured JSON** — queryable by log aggregation systems (ELK,
  CloudWatch, Stackdriver).
- **Log field names are camelCase** (`requestId`, `correlationId`, `latencyMs`,
  `statusCode`, `errorType`, `errorMessage`, `amountCents`) as defined in
  [`US-013`](../../03-user-stories/US-013.md).
- **Every request log includes a correlation ID** — enables end-to-end tracing
  across service boundaries.
- **Never log secrets** — passwords, tokens, API keys, or PII are excluded from
  logs.
- **Log levels**: `debug` (development), `info` (normal operations), `warn`
  (recoverable issues), `error` (failures).
- **Log at service boundaries** — HTTP requests, Kafka publishes/consumes,
  external API calls.

## Metrics (Prometheus)

```java
// Metrics — Micrometer + Prometheus actuator endpoint
Counter transfersInitiated = meterRegistry.counter("transfers_initiated_total");
Timer sagaDuration = meterRegistry.timer("transfer_saga_duration_seconds");
// JVM, Cassandra driver, and Kafka client metrics are auto-configured.
```

### Required metrics

| Metric                             | Type      | Labels               | Purpose                           |
| ---------------------------------- | --------- | -------------------- | --------------------------------- |
| `http_requests_total`              | Counter   | method, path, status | Request volume and error rates    |
| `http_request_duration_seconds`    | Histogram | method, path         | Latency distribution              |
| `transfers_completed_total`        | Counter   | —                    | Successful transfer count         |
| `transfers_failed_total`           | Counter   | —                    | Failed transfer count             |
| `kafka_consumer_lag`               | Gauge     | —                    | Consumer lag behind latest offset |
| `cassandra_query_duration_seconds` | Histogram | query, consistency   | DB query latency                  |

## Distributed Tracing (OpenTelemetry)

- **Correlation ID** (`X-Request-ID`, `X-Correlation-ID`) propagates across
  service boundaries.
- **OpenTelemetry** traces span HTTP → Kafka → Cassandra boundaries.
- **Trace ID** included in all structured logs for correlation.
- **Required for**: transfer flow (initiation → Kafka → consumer → DB).

## Alerts

| Alert               | Condition           | Severity |
| ------------------- | ------------------- | -------- |
| High error rate     | error rate > 1%     | Critical |
| High p99 latency    | p99 latency > 2s    | Warning  |
| Kafka consumer lag  | lag > 1000 messages | Critical |
| Disk usage          | > 80%               | Warning  |
| Service unavailable | 5xx responses > 5%  | Critical |

## Cross-references

- Go best practices index: [`go.md`](./go.md)
- Non-functional requirements:
  [`NFR-050..053`](../../01-requirements/non-functional-requirements.md#observability)
- Architecture:
  [`docs/04-architecture.md`](../../04-architecture.md#10-scalability-considerations)
- Operations:
  [`docs/12-operations/monitoring-alerting.md`](../../12-operations/monitoring-alerting.md)
- Planned test: `test_observability` (verifies logs include correlation IDs,
  metrics are registered)
