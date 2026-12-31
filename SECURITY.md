# Security policy

## Supported versions

The `master` branch is supported. Security fixes are applied to the default
branch; there are no long-term support release lines.

## Reporting a vulnerability

Do not disclose security vulnerabilities in public GitHub issues.

Please report privately through GitHub's private security advisory workflow for
this repository when available, or contact the maintainer through the channels
listed on <https://github.com/hieudoanm>.

Include reproduction steps, affected versions or commits, platform details, and
any relevant logs with secrets and personal data removed.

## Security posture

open.bank is a demonstration/educational banking application:

- **it is not production banking software** — do not deploy it with real money
  or real customer data;
- authentication, transactions and event sourcing are illustrative
  implementations;
- no real credentials or account data may ever be committed.

## Sensitive areas

Extra review is required for changes involving:

- authentication and session handling;
- money movement / transaction logic (idempotency, race conditions);
- event-store integrity;
- input validation at API boundaries.
