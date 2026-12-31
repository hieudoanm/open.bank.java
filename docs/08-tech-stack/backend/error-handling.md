# Open Bank — Backend Error Handling

_Backend · part of the [Open Bank tech stack](../../08-tech-stack.md) decision
record · see the [backend index](./README.md)._

## 1. Error Envelope

Every error response — across all services — uses one envelope:

```json
{
  "error": {
    "code": "INSUFFICIENT_FUNDS",
    "message": "The source account does not have enough funds for this transfer.",
    "requestId": "0f8fad5b-d9cb-469f-a165-70867728950e"
  }
}
```

`code` is a stable machine-readable screaming-snake token; `message` is
human-readable and never leaks internals; `requestId` correlates with logs.

## 2. Typed Domain Errors

```java
public abstract sealed class DomainError extends RuntimeException
    permits InsufficientFundsError, AccountNotFoundError, DuplicateTransferError {
  protected DomainError(String message) { super(message); }
  public abstract String code();
  public abstract HttpStatus status();
}
```

Sealed types enumerate the domain errors a service can raise; services throw
them, controllers never catch them.

## 3. Central Mapping

One `@RestControllerAdvice` per service maps everything to the envelope:

| Source                             | Status | Code pattern               |
| ---------------------------------- | ------ | -------------------------- |
| `MethodArgumentNotValidException`  | 400    | `VALIDATION_FAILED`        |
| missing `Idempotency-Key`          | 400    | `IDEMPOTENCY_KEY_REQUIRED` |
| authentication failure             | 401    | `UNAUTHENTICATED`          |
| account ownership violation        | 404    | `ACCOUNT_NOT_FOUND`        |
| `InsufficientFundsError`           | 422    | `INSUFFICIENT_FUNDS`       |
| duplicate idempotency key conflict | 409    | `DUPLICATE_REQUEST`        |
| anything unexpected                | 500    | `INTERNAL`                 |

Deny by default: accessing another user's resource is a `404`, never a `403`
that discloses existence.

## 4. Rules

1. Exceptions are typed; no `throw new RuntimeException` in business logic.
2. Errors crossing service boundaries are reconstructed from the envelope —
   never serialized Java exceptions.
3. Every 5xx is logged with the request ID and stack trace; 4xx are logged at
   info level without stack traces.
4. Kafka consumer errors do not produce envelopes — they drive retry/DLQ
   behaviour per [`kafka.md`](./kafka.md).
