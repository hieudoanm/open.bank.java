# Open Bank — Java Code Style

_Backend · part of the [Open Bank tech stack](../../08-tech-stack.md) decision
record · see the [backend index](./README.md)._

## 1. Formatting

- **google-java-format** (via the Spotless Gradle plugin) is the only formatter;
  `spotlessCheck` runs in CI and must pass.
- No custom formatting configuration — the point of google-java-format is that
  there is nothing to bikeshed.

## 2. Static Analysis

| Tool        | Scope                                           |
| ----------- | ----------------------------------------------- |
| Error Prone | compile-time bug patterns, enforced as errors   |
| NullAway    | no implicit nulls; `@Nullable` must be explicit |
| Checkstyle  | naming, imports, structural rules               |
| SpotBugs    | bytecode-level defect patterns on CI            |

Never suppress a warning without a comment explaining why.

## 3. Language Use

- Java 21: records for DTOs and domain values, `switch` expressions, pattern
  matching, virtual threads. No raw types, no `Vector`/`Hashtable` legacy.
- Immutability by default: `final` fields, immutable collections returned from
  getters, records preferred over mutable classes.
- `Optional` only as a return type for genuinely-absent values; never in fields
  or parameters.
- Exceptions: domain errors are typed exceptions mapped by the controller
  advice; never use exceptions for ordinary validation flow inside services
  where a result type expresses it better.
- Money is integer minor units (`long` cents) in a `Money` record — never
  `double`, never `BigDecimal` for storage.

## 4. Naming

- Services: `TransferService`, repositories: `AccountRepository`, controllers:
  `TransferController`, consumers: `TransferEventConsumer`.
- CQL migration files: `V001__create_accounts_table.cql` ordering.
- Test classes mirror the class under test: `TransferServiceTest`.

## 5. Dependency Policy

Versions are pinned in `gradle/libs.versions.toml` with Gradle dependency
verification enabled. New dependencies require justification in the PR: prefer
the JDK and Spring ecosystem over third-party utility libraries. No Lombok —
records and modern Java cover its use cases without annotation-processing magic.
