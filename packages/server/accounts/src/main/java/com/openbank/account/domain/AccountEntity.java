package com.openbank.account.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "accounts")
public class AccountEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true)
    private UUID userId;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false)
    private long balanceCents;

    @Version
    private long version;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected AccountEntity() {
    }

    public AccountEntity(UUID id, UUID userId, String currency, long openingBalanceCents) {
        this.id = id;
        this.userId = userId;
        this.currency = currency;
        this.balanceCents = openingBalanceCents;
        this.createdAt = Instant.now();
        this.updatedAt = createdAt;
    }

    public void debit(long amountCents) {
        if (amountCents <= 0) throw new IllegalArgumentException("amount must be positive");
        if (balanceCents < amountCents) throw new IllegalStateException("insufficient funds");
        balanceCents -= amountCents;
        updatedAt = Instant.now();
    }

    public void credit(long amountCents) {
        if (amountCents <= 0) throw new IllegalArgumentException("amount must be positive");
        balanceCents += amountCents;
        updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getCurrency() { return currency; }
    public long getBalanceCents() { return balanceCents; }
    public long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
