package com.openbank.transaction.api;

import com.openbank.common.api.ApiException;
import com.openbank.common.config.AuthPrincipal;
import com.openbank.transaction.domain.TransactionEntryEntity;
import com.openbank.transaction.repository.TransactionEntryRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
public class TransactionController {

    private final TransactionEntryRepository entries;

    public TransactionController(TransactionEntryRepository entries) {
        this.entries = entries;
    }

    @GetMapping("/api/v1/accounts/{accountId}/transactions")
    public TransactionListResponse transactions(
            @AuthenticationPrincipal AuthPrincipal principal,
            @PathVariable UUID accountId,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int limit
    ) {
        int boundedLimit = Math.max(1, Math.min(limit, 50));
        int offset = parseCursor(cursor);
        if (offset % boundedLimit != 0) {
            throw ApiException.validation("Invalid cursor");
        }
        Page<TransactionEntryEntity> page = entries.findByAccountIdAndUserIdOrderByOccurredAtDesc(
                accountId,
                principal.userId(),
                PageRequest.of(offset / boundedLimit, boundedLimit)
        );
        int nextOffset = offset + boundedLimit;
        return new TransactionListResponse(
                page.getContent().stream().map(this::toResponse).toList(),
                page.hasNext() ? String.valueOf(nextOffset) : null,
                page.hasNext()
        );
    }

    @GetMapping({"/healthz", "/readyz"})
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }

    private TransactionResponse toResponse(TransactionEntryEntity entry) {
        return new TransactionResponse(
                entry.getId(),
                entry.getTransferId(),
                entry.getTransactionType(),
                entry.getAmountCents(),
                entry.getCounterpartyAccountId(),
                entry.getStatus(),
                entry.getOccurredAt()
        );
    }

    private int parseCursor(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return 0;
        }
        try {
            return Math.max(0, Integer.parseInt(cursor));
        } catch (NumberFormatException exception) {
            throw ApiException.validation("Invalid cursor");
        }
    }
}
