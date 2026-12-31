package com.openbank.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
public class GatewayController {

    private final GatewayProxyService proxy;
    private final String authUrl;
    private final String accountUrl;
    private final String transferUrl;
    private final String transactionUrl;

    public GatewayController(
            GatewayProxyService proxy,
            @Value("${openbank.services.auth-url}") String authUrl,
            @Value("${openbank.services.account-url}") String accountUrl,
            @Value("${openbank.services.transfer-url}") String transferUrl,
            @Value("${openbank.services.transaction-url}") String transactionUrl
    ) {
        this.proxy = proxy;
        this.authUrl = authUrl;
        this.accountUrl = accountUrl;
        this.transferUrl = transferUrl;
        this.transactionUrl = transactionUrl;
    }

    @PostMapping("/api/v1/register")
    public ResponseEntity<String> register(@RequestBody String body) {
        return proxy.forward(authUrl, "/api/v1/register", HttpMethod.POST, null, null, body);
    }

    @PostMapping("/api/v1/login")
    public ResponseEntity<String> login(@RequestBody String body) {
        return proxy.forward(authUrl, "/api/v1/login", HttpMethod.POST, null, null, body);
    }


    @PostMapping("/api/v1/refresh")
    public ResponseEntity<String> refresh(@RequestBody String body) {
        return proxy.forward(authUrl, "/api/v1/refresh", HttpMethod.POST, null, null, body);
    }

    @PostMapping("/api/v1/logout")
    public ResponseEntity<String> logout(@RequestBody String body) {
        return proxy.forward(authUrl, "/api/v1/logout", HttpMethod.POST, null, null, body);
    }

    @GetMapping("/api/v1/accounts/me/balance")
    public ResponseEntity<String> myBalance(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return proxy.forward(accountUrl, "/api/v1/accounts/me/balance", HttpMethod.GET, authorization, null, null);
    }

    @GetMapping("/api/v1/accounts/{accountId}/balance")
    public ResponseEntity<String> balance(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @PathVariable UUID accountId
    ) {
        return proxy.forward(accountUrl, "/api/v1/accounts/" + accountId + "/balance", HttpMethod.GET, authorization, null, null);
    }

    @GetMapping("/api/v1/accounts/{accountId}/transactions")
    public ResponseEntity<String> transactions(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @PathVariable UUID accountId,
            @RequestParam(required = false) String cursor,
            @RequestParam(required = false) Integer limit
    ) {
        StringBuilder path = new StringBuilder("/api/v1/accounts/" + accountId + "/transactions");
        String separator = "?";
        if (cursor != null) {
            path.append(separator).append("cursor=").append(cursor);
            separator = "&";
        }
        if (limit != null) {
            path.append(separator).append("limit=").append(limit);
        }
        return proxy.forward(transactionUrl, path.toString(), HttpMethod.GET, authorization, null, null);
    }

    @PostMapping("/api/v1/transfers")
    public ResponseEntity<String> initiateTransfer(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestBody String body
    ) {
        return proxy.forward(transferUrl, "/api/v1/transfers", HttpMethod.POST, authorization, idempotencyKey, body);
    }

    @GetMapping("/api/v1/transfers/{transferId}")
    public ResponseEntity<String> getTransfer(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @PathVariable UUID transferId
    ) {
        return proxy.forward(transferUrl, "/api/v1/transfers/" + transferId, HttpMethod.GET, authorization, null, null);
    }

    @GetMapping({"/healthz", "/readyz"})
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
