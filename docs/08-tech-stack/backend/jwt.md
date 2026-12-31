# Open Bank — JWT Best Practices

_Backend · part of the [Open Bank tech stack](../../08-tech-stack.md) decision
record · see the [backend index](./README.md)._

## 1. Purpose

This document defines how Open Bank issues, validates, rotates, and revokes JWT
access tokens and refresh tokens. It is the **how**; the **why** (RS256,
short-lived access tokens, hashed refresh tokens) lives in
[`§8`](../../08-tech-stack.md#8-authentication).

JWTs keep the API stateless and horizontally scalable. RS256 lets verification
happen with a public key only — the private key never leaves the signing
service.

## 2. Token Lifetimes

| Token type    | Algorithm           | Lifetime   | Storage              | Revocation                                  |
| ------------- | ------------------- | ---------- | -------------------- | ------------------------------------------- |
| Access token  | RS256               | 15 minutes | Client (memory only) | Short expiry; no server-side revocation     |
| Refresh token | SHA-256 hash stored | 7 days     | Hashed in Cassandra  | Explicit revoke on logout / password change |

**Rules:**

- Access tokens expire after 15 minutes; clients must use the refresh endpoint
  to obtain new ones.
- Refresh tokens are hashed (SHA-256) before storage — a database leak does not
  yield usable tokens.
- Refresh tokens are rotated on every use (new refresh token issued, old one
  revoked).
- Refresh tokens are invalidated on logout or password change.

## 3. Token Claims

### Access Token Claims

```java
// core/auth/AccessClaims.java — built with Nimbus JWT claims
JwtClaimsSet claims = new JwtClaimsSet.Builder()
    .subject(userId)
    .claim("accountId", accountId)
    .claim("email", email)
    .jwtID(UUID.randomUUID().toString())
    .build();
```

**Required claims:**

- `sub` — subject (user ID)
- `accountId` — account ID for ownership checks
- `email` — user email
- `iat` — issued at
- `exp` — expiration (15 minutes from issue)
- `jti` — JWT ID (unique token identifier, for potential blocklisting)

### Refresh Token

Stored as `SHA-256(token_value)` in the `refresh_tokens` table with `user_id`,
`expires_at`, and `revoked_at`.

## 4. Signing & Validation

### Key Management

```java
// core/auth/KeyManager.java
@Component
public class KeyManager {
  private final RSAPrivateKey privateKey;
  private final RSAPublicKey publicKey;
  private final String keyId;

  public KeyManager(AppProperties props) {
    // Parse PEM files into RSAPrivateKey/RSAPublicKey
    // Validate key sizes (min 2048 bits)
  }
}
```

**Rules:**

- Private key signs access tokens; public key verifies them.
- Keys rotated every 90 days.
- Old public keys retained during rotation for in-flight token verification.
- Keys loaded from environment variables or secret manager — never committed to
  the repository.

### Signing an Access Token

```java
public String signAccessToken(String userId, String accountId, String email) {
  Instant now = clock.instant();
  var claims = new JwtClaimsSet.Builder()
      .subject(userId)
      .claim("accountId", accountId)
      .claim("email", email)
      .issueTime(Date.from(now))
      .expirationTime(Date.from(now.plus(Duration.ofMinutes(15))))
      .jwtID(UuidCreator.getTimeOrderedEpoch().toString())
      .build();
  var header = new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(keyId).build();
  var jwt = new SignedJWT(header, claims);
  jwt.sign(new RSASSASigner(privateKey));
  return jwt.serialize();
}
```

**Rules:**

- Always sign with RS256.
- Include `kid` (key ID) header for key rotation support.
- Set `exp` — never issue tokens without expiration.
- Use UUID v7 for `jti`.

### Validating an Access Token

```java
// Validation is framework-enforced: NimbusJwtDecoder with the RS256 public key.
// Spring Security rejects wrong algorithms, expired tokens, and missing claims
// before any controller runs — do not hand-roll parsing.
@Bean
JwtDecoder jwtDecoder(AppProperties props) {
  return NimbusJwtDecoder.withPublicKey(loadPublicKey(props.jwt().publicKeyPath()))
      .build();
}
```

**Rules:**

- Validate the signing method is RS256 — reject `none` and HS256.
- Check `exp`, `iat`, `nbf` via `jwt.ParseWithClaims`.
- Reject tokens with missing required claims (`sub`, `accountId`, `email`).

## 5. Refresh Token Flow

### Issue Refresh Token (on login)

```java
public String issueRefreshToken(String userId) {
  String raw = UUID.randomUUID().toString();
  String hash = DigestUtils.sha256Hex(raw);

  // Store hash in Cassandra
  refreshTokenRepository.insert(hash, userId, Instant.now().plus(Duration.ofDays(7)));
  return raw; // Return raw token to client once
}
```

### Rotate Refresh Token (on refresh)

```java
public RotatedTokens rotateRefreshToken(String oldHash) {
  // 1. Look up old hash
  RefreshToken rt = refreshTokenRepository.findByHash(oldHash)
      .filter(t -> t.revokedAt() == null)
      .orElseThrow(() -> new InvalidRefreshTokenError("invalid or revoked refresh token"));
  if (Instant.now().isAfter(rt.expiresAt())) {
    throw new InvalidRefreshTokenError("refresh token expired");
  }

  // 2. Revoke old hash
  refreshTokenRepository.revoke(oldHash);

  // 3. Issue new refresh token + 4. Issue new access token
  String newRaw = issueRefreshToken(rt.userId());
  String accessToken = keyManager.signAccessToken(rt.userId(), rt.accountId(), rt.email());
  return new RotatedTokens(accessToken, newRaw);
}
```

**Rules:**

- Refresh tokens are rotated on every use — old hash revoked, new hash issued.
- Revoked refresh tokens cannot be reused.
- Expired refresh tokens require re-login.

### Logout (Revoke Refresh Token)

```java
public void revokeRefreshToken(String rawToken) {
  String hash = DigestUtils.sha256Hex(rawToken);
  refreshTokenRepository.revoke(hash);
}
```

**Rules:**

- Logout revokes the refresh token hash.
- Password change revokes all refresh tokens for the user (force re-login on all
  devices).

## 6. Spring Boot Middleware

```java
// Authentication is the Spring Security filter chain (see spring-boot.md §4).
// The JWT principal is injected as Authentication; ownership checks compare
// principal.getName() with the account owner — never a client-supplied ID.
@GetMapping("/{accountId}")
public AccountResponse get(@PathVariable String accountId, Authentication auth) {
  return accounts.getForOwner(accountId, auth.getName()); // 404 when not owned
}
```

**Rules:**

- Extract bearer token from `Authorization: Bearer <token>` header.
- Validate with `jwt.ParseWithClaims` (RS256 only).
- Store claims in Spring Boot context via `c.Set` for handlers to read.
- `c.Abort()` after writing error — stops the handler chain.

## 7. Password Hashing (Argon2id)

```java
// core/security/PasswordHasher.java — Argon2id via Spring Security crypto
public class PasswordHasher {
  private final Argon2PasswordEncoder encoder =
      Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();

  public String hash(String password) {
    return encoder.encode(password);
  }

  public boolean verify(String password, String hash) {
    return encoder.matches(password, hash);
  }
}
```

**Rules:**

- Argon2id: memory=64MB, iterations=3, parallelism=4, key length=32 bytes.
- Random 16-byte salt per password.
- Use `subtle.ConstantTimeCompare` for comparison — never `==`.
- Password minimum: 12 characters, uppercase + lowercase + number + symbol.
- Passwords are hashed before storage; never logged or returned in responses.

## 8. Key Rotation

Every 90 days:

1. Generate a new RSA key pair.
2. Sign new tokens with the new private key; set `kid` to the new key ID.
3. Keep the old public key in the validation key map (indexed by `kid`) so
   in-flight tokens still verify.
4. After all old tokens have expired (15 minutes), retire the old public key.
5. Store the new private key in secret manager; update application
   configuration.

**Rules:**

- Rotation is transparent to clients — no re-login required.
- Old public keys retained until all tokens signed with the old private key have
  expired.
- Rotation events logged and audited.

## 9. Security Rules

| Rule                                    | Reason                                     |
| --------------------------------------- | ------------------------------------------ |
| RS256 only — reject `none` and HS256    | Prevents algorithm confusion attacks       |
| Access tokens expire in 15 minutes      | Limits window of opportunity if stolen     |
| Refresh tokens hashed in DB             | Database leak does not yield usable tokens |
| Refresh token rotation on every use     | Detects token reuse / theft                |
| Revoke on logout and password change    | Force re-login on all devices              |
| `kid` header for key rotation           | Zero-downtime key rotation                 |
| No sensitive data in token payload      | JWTs are base64-encoded, not encrypted     |
| Access tokens carry no PII beyond email | Minimise exposure if token is logged       |

## 10. Code Style

- **`jwt.ParseWithClaims`** — never `jwt.Parse` without claims validation.
- **Signing method check** — reject anything that is not
  `*jwt.SigningMethodRSA`.
- **`subtle.ConstantTimeCompare`** — never `==` for token/password comparison.
- **Keys from environment or secret manager** — never hardcoded or committed.
- **`c.Set` / `c.Get`** for Spring Boot context values (user_id, account_id).
- **`c.Abort()`** after writing an authentication error response.

---

↑ Part of the [Open Bank tech stack](../../08-tech-stack.md) decision record ·
see the [backend index](./README.md).
