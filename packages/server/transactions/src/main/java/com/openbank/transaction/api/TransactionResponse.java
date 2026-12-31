package com.openbank.transaction.api;

import com.openbank.common.event.TransferStatus;
import com.openbank.transaction.domain.TransactionType;

import java.time.Instant;
import java.util.UUID;

public record TransactionResponse(
        UUID transactionId,
        UUID transferId,
        TransactionType type,
        long amountCents,
        UUID counterpartyAccountId,
        TransferStatus status,
        Instant createdAt
) {
}
