package com.openbank.transfer.service;

import java.time.Instant;
import java.util.UUID;

public record AccountLookupResponse(
        UUID accountId,
        UUID userId,
        long balanceCents,
        String currencyCode,
        Instant updatedAt
) {
}
