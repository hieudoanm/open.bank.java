package com.openbank.transaction.domain;

import com.openbank.common.event.TransferStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transaction_entries")
public class TransactionEntryEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID accountId;

    @Column(nullable = false)
    private UUID userId;

    @Column(nullable = false)
    private UUID transferId;

    @Column(nullable = false)
    private UUID counterpartyAccountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TransactionType transactionType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransferStatus status;

    @Column(nullable = false)
    private long amountCents;

    @Column(nullable = false)
    private long balanceAfterCents;

    @Column(nullable = false)
    private Instant occurredAt;

    protected TransactionEntryEntity() {
    }

    public TransactionEntryEntity(
            UUID accountId,
            UUID userId,
            UUID transferId,
            UUID counterpartyAccountId,
            TransactionType transactionType,
            TransferStatus status,
            long amountCents,
            long balanceAfterCents,
            Instant occurredAt
    ) {
        this.id = UUID.randomUUID();
        this.accountId = accountId;
        this.userId = userId;
        this.transferId = transferId;
        this.counterpartyAccountId = counterpartyAccountId;
        this.transactionType = transactionType;
        this.status = status;
        this.amountCents = amountCents;
        this.balanceAfterCents = balanceAfterCents;
        this.occurredAt = occurredAt;
    }

    public UUID getId() { return id; }
    public UUID getAccountId() { return accountId; }
    public UUID getUserId() { return userId; }
    public UUID getTransferId() { return transferId; }
    public UUID getCounterpartyAccountId() { return counterpartyAccountId; }
    public TransactionType getTransactionType() { return transactionType; }
    public TransferStatus getStatus() { return status; }
    public long getAmountCents() { return amountCents; }
    public long getBalanceAfterCents() { return balanceAfterCents; }
    public Instant getOccurredAt() { return occurredAt; }
}
