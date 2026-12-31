package com.openbank.transaction.repository;

import com.openbank.transaction.domain.TransactionEntryEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TransactionEntryRepository extends JpaRepository<TransactionEntryEntity, UUID> {

    Page<TransactionEntryEntity> findByAccountIdAndUserIdOrderByOccurredAtDesc(UUID accountId, UUID userId, Pageable pageable);
}
