package com.openbank.account.api;

import com.openbank.account.domain.AccountEntity;
import com.openbank.account.repository.AccountRepository;
import com.openbank.common.api.ApiException;
import com.openbank.common.config.AuthPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
public class AccountController {

    private final AccountRepository accounts;

    public AccountController(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/api/v1/accounts/me/balance")
    public BalanceResponse myBalance(@AuthenticationPrincipal AuthPrincipal principal) {
        return accounts.findByUserId(principal.userId())
                .map(this::toBalance)
                .orElseThrow(() -> ApiException.notFound("ACCOUNT_NOT_FOUND", "Account not found"));
    }

    @GetMapping("/api/v1/accounts/{accountId}/balance")
    public BalanceResponse balance(@AuthenticationPrincipal AuthPrincipal principal, @PathVariable UUID accountId) {
        return accounts.findByIdAndUserId(accountId, principal.userId())
                .map(this::toBalance)
                .orElseThrow(() -> ApiException.notFound("ACCOUNT_NOT_FOUND", "Account not found"));
    }

    @GetMapping("/internal/accounts/user/{userId}")
    public AccountLookupResponse findByUser(@PathVariable UUID userId) {
        return accounts.findByUserId(userId)
                .map(this::toLookup)
                .orElseThrow(() -> ApiException.notFound("ACCOUNT_NOT_FOUND", "Account not found"));
    }

    @GetMapping("/internal/accounts/{accountId}")
    public AccountLookupResponse findById(@PathVariable UUID accountId) {
        return accounts.findById(accountId)
                .map(this::toLookup)
                .orElseThrow(() -> ApiException.notFound("ACCOUNT_NOT_FOUND", "Account not found"));
    }

    @GetMapping({"/healthz", "/readyz"})
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }

    private BalanceResponse toBalance(AccountEntity account) {
        return new BalanceResponse(account.getId(), account.getBalanceCents(), account.getCurrency(), account.getUpdatedAt());
    }

    private AccountLookupResponse toLookup(AccountEntity account) {
        return new AccountLookupResponse(account.getId(), account.getUserId(), account.getBalanceCents(), account.getCurrency(), account.getUpdatedAt());
    }
}
