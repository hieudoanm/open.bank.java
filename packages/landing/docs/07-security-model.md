# The security model

> **The interview question:** "Walk me through authentication end to end —
> password storage, token issuance, verification, rotation, revocation. Then
> tell me how an attacker enumerates your users and what stops them."

## The short answer

RS256 asymmetric JWTs so the signing key never leaves the auth service;
short-lived access tokens with rotating, hashed refresh tokens; Argon2id for
passwords; ownership verified against the token principal rather than anything
the client sends; and 404-instead-of-403 so resource existence is never an
oracle.

## Password storage — Argon2id

Passwords are hashed with Argon2id — memory-hard by construction, which is the
property that matters against modern cracking: GPUs have enormous compute but
limited memory bandwidth per core, so memory-hardness imposes real cost per
guess in a way that pure iteration counts (PBKDF2) no longer do. Per-user salt,
parameters tuned so verification takes ~100ms on the target hardware — fast
enough for login, ruinous at the billions-of-guesses scale.

## Token architecture

| Token   | Algorithm           | Lifetime   | Storage                          |
| ------- | ------------------- | ---------- | -------------------------------- |
| Access  | RS256               | 15 minutes | Client memory only               |
| Refresh | opaque, SHA-256 hashed at rest | 7 days | Cassandra `refresh_tokens` |

**Why RS256 over HS256:** verification needs only the public key. The gateway
and every service verify tokens without ever possessing the signing key — a
compromised read-only service cannot mint tokens. With HS256 every verifier
holds the secret, so every verifier is a potential signer; the blast radius of
any single compromise is total.

**Why 15-minute access tokens:** no server-side revocation exists for access
tokens (that's the price of statelessness), so the lifetime *is* the revocation
window. Fifteen minutes bounds the damage of a leaked token without making
refresh traffic dominant.

**Refresh token defense in depth:**

1. **Hashed at rest** — a database leak yields hashes, not usable tokens.
2. **Rotated on every use** — each refresh invalidates the old token. If an
   old token is ever used again, that's a theft signal: something replayed it.
3. **Revoked on logout and password change** — the explicit invalidation path.

## Authorization — the principal is the only truth

The JWT subject/account claims are the identity; nothing the client provides in
a path or body is trusted:

```text
GET /v1/accounts/{id}
  → look up account
  → account.ownerId != token.subject → 404
```

Note what does *not* happen: possession of the account ID is not treated as
authorization. IDs are unguessable UUIDs, but unguessability is not a security
control — IDs leak through logs, screenshots, browser history, referer
headers. Authorization is verified, every time, against the authenticated
principal.

## Why 404, not 403

A 403 says "this exists and you may not see it" — an enumeration oracle. An
attacker probing account IDs learns which IDs are real accounts. A 404 is
indistinguishable from nonexistence; the oracle dies. This is the
insecure-direct-object-reference lesson applied deliberately: existence itself
is sensitive in a financial system.

## Rate limiting and lockout

Login endpoints are rate-limited per identity and per IP, with lockout after
repeated failures — the classic controls, sized so credential stuffing becomes
uneconomical while a legitimate user who mistypes twice never notices. Keys,
lockout windows, and limits are configuration, not code — attack surfaces
change faster than deployments.

## The follow-up questions

**"Key rotation?"** Tokens carry a `kid` header; keys rotate on a 90-day cycle
with old public keys retained for the maximum in-flight token lifetime. The
private key lives in a secret manager, never in the repository — the k8s
manifests reference it through the cluster secret contract.

**"What if the auth service is compromised?"** Worst case in this design: the
signing key is there. But every other service still enforces ownership checks,
rate limits, and keyspace isolation — compromise of one service is not
compromise of the money. Rotation plus revocation shrinks the window; layered
invariants shrink the blast radius.

**"Why not sessions?"** Server-side sessions give instant revocation at the
cost of a shared session store hit on every request and stateful scaling. The
15-minute access token is the deliberate trade: bounded revocation lag in
exchange for stateless verification at the edge. For a banking system with
higher stakes, the honest answer is shorter lifetimes plus refresh rotation —
or sessions, accepting the infrastructure cost.
