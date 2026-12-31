package com.openbank.account.api;

import java.time.Instant;
import java.util.UUID;

public record BalanceResponse(UUID accountId, long balanceCents, String currencyCode, Instant updatedAt) {
}
