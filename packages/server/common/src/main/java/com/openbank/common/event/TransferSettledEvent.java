package com.openbank.common.event;

import java.time.Instant;
import java.util.UUID;

public record TransferSettledEvent(
        UUID eventId,
        UUID transferId,
        TransferStatus status,
        String failureReason,
        UUID sourceAccountId,
        UUID destinationAccountId,
        UUID sourceUserId,
        UUID destinationUserId,
        long amountCents,
        Long sourceBalanceAfterCents,
        Long destinationBalanceAfterCents,
        Instant occurredAt
) {
}
