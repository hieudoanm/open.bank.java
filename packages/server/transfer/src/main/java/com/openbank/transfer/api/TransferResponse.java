package com.openbank.transfer.api;

import com.openbank.common.event.TransferStatus;

import java.time.Instant;
import java.util.UUID;

public record TransferResponse(
        UUID transferId,
        TransferStatus status,
        Instant createdAt,
        long amountCents,
        UUID sourceAccountId,
        UUID destinationAccountId,
        Instant updatedAt,
        String failureReason
) {
}
