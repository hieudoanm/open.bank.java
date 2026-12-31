# Open Bank — Backend Configuration

_Backend · part of the [Open Bank tech stack](../../08-tech-stack.md) decision
record · see the [backend index](./README.md)._

## 1. Configuration Structure

All configuration is environment-driven, bound to immutable
`@ConfigurationProperties` records at startup. Services fail fast on missing
required values — no defaults for secrets, hosts, or keys.

```java
@ConfigurationProperties(prefix = "openbank")
public record AppProperties(
    List<String> corsOrigins,
    CassandraProperties cassandra,
    KafkaProperties kafka,
    JwtProperties jwt) {

  public record CassandraProperties(List<String> contactPoints, String keyspace, String localDatacenter) {}
  public record KafkaProperties(List<String> bootstrapServers, String consumerGroup) {}
  public record JwtProperties(String publicKeyPath, String privateKeyPath, Duration accessTtl, Duration refreshTtl) {}
}
```

```yaml
# application.yaml — non-secret defaults only
spring:
  threads:
    virtual:
      enabled: true
openbank:
  cassandra:
    contact-points: ${CASSANDRA_CONTACT_POINTS}
    keyspace: ${CASSANDRA_KEYSPACE}
    local-datacenter: datacenter1
  kafka:
    bootstrap-servers: ${KAFKA_BOOTSTRAP_SERVERS}
    consumer-group: ${SERVICE_NAME}
```

## 2. Required Environment Variables

| Variable                   | Purpose                               |
| -------------------------- | ------------------------------------- |
| `CASSANDRA_CONTACT_POINTS` | comma-separated Cassandra hosts       |
| `CASSANDRA_KEYSPACE`       | service-owned keyspace                |
| `KAFKA_BOOTSTRAP_SERVERS`  | comma-separated Kafka brokers         |
| `JWT_PRIVATE_KEY_PATH`     | RS256 signing key (auth service only) |
| `JWT_PUBLIC_KEY_PATH`      | RS256 verification key (all services) |
| `CORS_ORIGINS`             | allowed origins, comma-separated      |

`.env.example` documents development values; real secrets never enter the
repository. Docker Compose injects these per service.

## 3. Rules

1. Configuration is read once at startup and injected; no static access to
   `System.getenv` outside the configuration binding.
2. Services refuse to start when required configuration is missing or invalid.
3. No environment-specific `if` branches in business logic — behavioural
   differences belong in configuration values.
