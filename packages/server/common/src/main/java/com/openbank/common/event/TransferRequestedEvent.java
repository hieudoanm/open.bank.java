package com.openbank.common.event;

import java.time.Instant;
import java.util.UUID;

public record TransferRequestedEvent(
        UUID eventId,
        UUID transferId,
        UUID sourceAccountId,
        UUID destinationAccountId,
        long amountCents,
        String idempotencyKey,
        String correlationId,
        Instant occurredAt
) {
}
