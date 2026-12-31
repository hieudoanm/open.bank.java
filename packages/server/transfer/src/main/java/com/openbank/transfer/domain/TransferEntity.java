package com.openbank.transfer.domain;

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
@Table(name = "transfers")
public class TransferEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID sourceAccountId;

    @Column(nullable = false)
    private UUID sourceUserId;

    @Column(nullable = false)
    private UUID destinationAccountId;

    @Column(nullable = false)
    private UUID destinationUserId;

    @Column(nullable = false)
    private long amountCents;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransferStatus status;

    @Column(nullable = false, unique = true)
    private String idempotencyKey;

    @Column(nullable = false, length = 64)
    private String payloadHash;

    @Column
    private String failureReason;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected TransferEntity() {
    }

    public TransferEntity(
            UUID sourceAccountId,
            UUID sourceUserId,
            UUID destinationAccountId,
            UUID destinationUserId,
            long amountCents,
            String idempotencyKey,
            String payloadHash
    ) {
        this.id = UUID.randomUUID();
        this.sourceAccountId = sourceAccountId;
        this.sourceUserId = sourceUserId;
        this.destinationAccountId = destinationAccountId;
        this.destinationUserId = destinationUserId;
        this.amountCents = amountCents;
        this.idempotencyKey = idempotencyKey;
        this.payloadHash = payloadHash;
        this.status = TransferStatus.PENDING;
        this.createdAt = Instant.now();
        this.updatedAt = createdAt;
    }

    public void markProcessing() {
        if (status == TransferStatus.PENDING) {
            status = TransferStatus.PROCESSING;
            updatedAt = Instant.now();
        }
    }

    public void markCompleted() {
        status = TransferStatus.COMPLETED;
        failureReason = null;
        updatedAt = Instant.now();
    }

    public void markFailed(String reason) {
        status = TransferStatus.FAILED;
        failureReason = reason;
        updatedAt = Instant.now();
    }

    public boolean isTerminal() {
        return status == TransferStatus.COMPLETED || status == TransferStatus.FAILED;
    }

    public UUID getId() { return id; }
    public UUID getSourceAccountId() { return sourceAccountId; }
    public UUID getSourceUserId() { return sourceUserId; }
    public UUID getDestinationAccountId() { return destinationAccountId; }
    public UUID getDestinationUserId() { return destinationUserId; }
    public long getAmountCents() { return amountCents; }
    public TransferStatus getStatus() { return status; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getPayloadHash() { return payloadHash; }
    public String getFailureReason() { return failureReason; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
