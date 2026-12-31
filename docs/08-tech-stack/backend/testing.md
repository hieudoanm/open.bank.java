# Open Bank — Backend Testing

_Backend · part of the [Open Bank tech stack](../../08-tech-stack.md) decision
record · see the [backend index](./README.md)._

## 1. Test Layers

| Layer       | Tools                                     | Scope                                    |
| ----------- | ----------------------------------------- | ---------------------------------------- |
| Unit        | JUnit 5, AssertJ, Mockito                 | services, validation, saga state machine |
| Integration | Testcontainers (Cassandra, Kafka)         | repositories, consumers, migrations      |
| API         | `@SpringBootTest` + MockMvc/WebTestClient | controllers, error envelope, auth rules  |

Unit tests must not start Spring contexts or touch infrastructure. Integration
tests run against **real** Cassandra and Kafka containers — no in-memory
substitutes — because LWT semantics and exactly-once-ish consumer behaviour are
the product's correctness core.

## 2. Conventions

```java
class TransferServiceTest {
  @Test
  void rejectsTransferWhenSourceAndDestinationAreTheSameAccount() {
    // arrange / act / assert, one behaviour per test
  }
}
```

- Test names describe behaviour in plain language; no `test1`, no asserts
  without messages on financial invariants.
- Assertions use AssertJ fluent chains (`assertThat(balance).isEqualTo(...)`).
- Time is always injected (`Clock` bean); tests control the clock.
- Money assertions compare exact minor units — never approximate.

## 3. Financial Invariants

Every transfer test class must cover: duplicate delivery (idempotent consumer),
insufficient funds rejection, saga compensation ordering, negative-balance
impossibility under concurrent debit attempts, and redelivery after consumer
crash. These are not optional extras — see
[`../../09-testing-strategy.md`](../../09-testing-strategy.md).

## 4. Coverage

Line coverage ≥80% on new/changed code, enforced in CI. Coverage of financial
branch logic must be 100% — an untested compensation path is a defect.
