# Open Bank — Spring Boot Best Practices

_Backend · part of the [Open Bank tech stack](../../08-tech-stack.md) decision
record · see the [backend index](./README.md)._

## 1. Purpose

This document defines how Spring Boot is used in Open Bank: application setup,
middleware, request binding, validation, error responses, and authentication. It
is the **how**; the **why** (trade-offs vs Quarkus/Micronaut/plain Jakarta EE)
lives in [`§5.1`](../../08-tech-stack.md#51-java--spring-boot).

Spring Boot is the HTTP layer only. Business logic never lives in controllers;
controllers bind input, call services, and write JSON responses.

## 2. Application Setup

```java
// api/ApiApplication.java
@SpringBootApplication
public class ApiApplication {
  public static void main(String[] args) {
    SpringApplication.run(ApiApplication.class, args);
  }
}
```

```java
// api/WebConfig.java
@Configuration
public class WebConfig {
  @Bean
  CorsConfigurationSource corsConfigurationSource(AppProperties props) {
    var config = new CorsConfiguration();
    config.setAllowedOrigins(props.corsOrigins());
    config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
    config.setAllowedHeaders(List.of(
        "Origin", "Content-Type", "Authorization", "Idempotency-Key", "X-Request-ID"));
    config.setAllowCredentials(true);
    config.setMaxAge(Duration.ofHours(12));
    var source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", config);
    return source;
  }
}
```

Health endpoints come from Spring Actuator: `/healthz` and `/readyz` are exposed
as probe groups, never implemented by hand.

## 3. Controllers

```java
@RestController
@RequestMapping("/v1/transfers")
public class TransferController {
  private final TransferService transfers;

  public TransferController(TransferService transfers) {
    this.transfers = transfers;
  }

  @PostMapping
  public ResponseEntity<TransferResponse> initiate(
      @Valid @RequestBody InitiateTransferRequest body,
      @RequestHeader("Idempotency-Key") String idempotencyKey,
      Authentication auth) {
    var result = transfers.initiate(body, idempotencyKey, auth.getName());
    return ResponseEntity.status(HttpStatus.ACCEPTED).body(result);
  }
}
```

Rules:

- Controllers never touch Cassandra or Kafka directly; they call services.
- Request DTOs are Java records with Bean Validation annotations (`@NotNull`,
  `@Positive`, `@Size`); validation failures map to the error envelope
  automatically.
- Every mutating endpoint requires the `Idempotency-Key` header.
- Response DTOs are records serialized by Jackson; no entities cross the
  boundary.

## 4. Authentication

JWT verification is a Spring Security resource-server filter chain:

```java
@Bean
SecurityFilterChain api(HttpSecurity http, JwtDecoder decoder) throws Exception {
  return http
      .csrf(csrf -> csrf.disable())
      .sessionManagement(sm -> sm.sessionCreationPolicy(STATELESS))
      .authorizeHttpRequests(auth -> auth
          .requestMatchers("/healthz", "/readyz", "/v1/auth/**").permitAll()
          .anyRequest().authenticated())
      .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.decoder(decoder)))
      .build();
}
```

The decoder is an `NimbusJwtDecoder` built from the RS256 public key loaded at
startup; keys rotate per [`jwt.md`](./jwt.md). No endpoint may bypass the chain
with manual header parsing.

## 5. Error Responses

All errors render through the shared envelope defined in
[`error-handling.md`](./error-handling.md) via a single `@RestControllerAdvice`;
controllers never build error bodies themselves.
