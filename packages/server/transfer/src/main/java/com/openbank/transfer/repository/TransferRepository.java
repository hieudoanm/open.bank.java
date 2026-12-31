package com.openbank.transfer.repository;

import com.openbank.transfer.domain.TransferEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TransferRepository extends JpaRepository<TransferEntity, UUID> {

    Optional<TransferEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<TransferEntity> findByIdAndSourceUserId(UUID id, UUID sourceUserId);
}
