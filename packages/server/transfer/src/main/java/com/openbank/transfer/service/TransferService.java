package com.openbank.transfer.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.openbank.common.api.ApiException;
import com.openbank.common.event.TransferRequestedEvent;
import com.openbank.transfer.api.TransferRequest;
import com.openbank.transfer.api.TransferResponse;
import com.openbank.transfer.domain.TransferEntity;
import com.openbank.transfer.repository.TransferRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class TransferService {

    private static final Logger log = LoggerFactory.getLogger(TransferService.class);
    private static final String IDEMPOTENCY_KEY_PATTERN = "[a-zA-Z0-9_-]{1,255}";

    private final TransferRepository transfers;
    private final AccountClient accountClient;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String transferRequestTopic;

    public TransferService(
            TransferRepository transfers,
            AccountClient accountClient,
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${openbank.kafka.transfer-request-topic}") String transferRequestTopic
    ) {
        this.transfers = transfers;
        this.accountClient = accountClient;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.transferRequestTopic = transferRequestTopic;
    }

    @Transactional
    public TransferResponse initiate(UUID userId, TransferRequest request, String idempotencyKey) {
        if (idempotencyKey == null || !idempotencyKey.matches(IDEMPOTENCY_KEY_PATTERN)) {
            throw ApiException.validation("Idempotency-Key must match [a-zA-Z0-9_-] and be 1-255 characters");
        }

        String payloadHash = payloadHash(userId, request);
        var existing = transfers.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            TransferEntity transfer = existing.get();
            if (!transfer.getPayloadHash().equals(payloadHash)) {
                throw ApiException.conflict("IDEMPOTENCY_KEY_EXISTS", "Idempotency key was reused with a different payload");
            }
            return toResponse(transfer);
        }

        AccountLookupResponse source = accountClient.findByUser(userId);
        AccountLookupResponse destination = accountClient.findById(request.destinationAccountId());
        if (source.accountId().equals(destination.accountId())) {
            throw ApiException.validation("Source and destination accounts must be different");
        }
        if (source.balanceCents() < request.amountCents()) {
            throw ApiException.unprocessable("INSUFFICIENT_FUNDS", "Insufficient funds");
        }

        TransferEntity transfer = transfers.save(new TransferEntity(
                source.accountId(),
                source.userId(),
                destination.accountId(),
                destination.userId(),
                request.amountCents(),
                idempotencyKey,
                payloadHash
        ));
        publishRequestAfterCommit(transfer, idempotencyKey);
        return toResponse(transfer);
    }

    @Transactional(readOnly = true)
    public TransferResponse getOwnedTransfer(UUID userId, UUID transferId) {
        return transfers.findByIdAndSourceUserId(transferId, userId)
                .map(this::toResponse)
                .orElseThrow(() -> ApiException.notFound("TRANSFER_NOT_FOUND", "Transfer not found"));
    }

    private void publishRequestAfterCommit(TransferEntity transfer, String idempotencyKey) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                TransferRequestedEvent event = new TransferRequestedEvent(
                        UUID.randomUUID(),
                        transfer.getId(),
                        transfer.getSourceAccountId(),
                        transfer.getDestinationAccountId(),
                        transfer.getAmountCents(),
                        idempotencyKey,
                        UUID.randomUUID().toString(),
                        Instant.now()
                );
                try {
                    kafkaTemplate.send(
                            transferRequestTopic,
                            transfer.getSourceAccountId().toString(),
                            objectMapper.writeValueAsString(event)
                    );
                } catch (JsonProcessingException exception) {
                    log.error("Unable to serialize transfer request {}", transfer.getId(), exception);
                }
            }
        });
    }

    private TransferResponse toResponse(TransferEntity transfer) {
        return new TransferResponse(
                transfer.getId(),
                transfer.getStatus(),
                transfer.getCreatedAt(),
                transfer.getAmountCents(),
                transfer.getSourceAccountId(),
                transfer.getDestinationAccountId(),
                transfer.getUpdatedAt(),
                transfer.getFailureReason()
        );
    }

    private String payloadHash(UUID userId, TransferRequest request) {
        String canonicalPayload = userId + ":" + request.destinationAccountId() + ":" + request.amountCents();
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(canonicalPayload.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
