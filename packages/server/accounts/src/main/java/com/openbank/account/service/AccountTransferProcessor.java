package com.openbank.account.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.openbank.account.domain.AccountEntity;
import com.openbank.account.domain.ProcessedEventEntity;
import com.openbank.account.repository.AccountRepository;
import com.openbank.account.repository.ProcessedEventRepository;
import com.openbank.common.event.TransferRequestedEvent;
import com.openbank.common.event.TransferSettledEvent;
import com.openbank.common.event.TransferStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.UUID;

@Service
public class AccountTransferProcessor {

    private static final Logger log = LoggerFactory.getLogger(AccountTransferProcessor.class);

    private final AccountRepository accounts;
    private final ProcessedEventRepository processedEvents;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String settlementTopic;

    public AccountTransferProcessor(
            AccountRepository accounts,
            ProcessedEventRepository processedEvents,
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${openbank.kafka.transfer-settlement-topic}") String settlementTopic
    ) {
        this.accounts = accounts;
        this.processedEvents = processedEvents;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.settlementTopic = settlementTopic;
    }

    @Transactional
    public void process(TransferRequestedEvent request) {
        if (processedEvents.existsById(request.eventId())) {
            return;
        }

        UUID firstId = request.sourceAccountId().compareTo(request.destinationAccountId()) <= 0
                ? request.sourceAccountId()
                : request.destinationAccountId();
        UUID secondId = firstId.equals(request.sourceAccountId()) ? request.destinationAccountId() : request.sourceAccountId();
        AccountEntity first = accounts.findByIdForUpdate(firstId).orElse(null);
        AccountEntity second = accounts.findByIdForUpdate(secondId).orElse(null);
        AccountEntity source = null;
        AccountEntity destination = null;
        if (first != null) {
            if (first.getId().equals(request.sourceAccountId())) {
                source = first;
            } else {
                destination = first;
            }
        }
        if (second != null) {
            if (second.getId().equals(request.sourceAccountId())) {
                source = second;
            } else {
                destination = second;
            }
        }

        TransferStatus status = TransferStatus.COMPLETED;
        String failureReason = null;
        if (source == null || destination == null) {
            status = TransferStatus.FAILED;
            failureReason = "ACCOUNT_NOT_FOUND";
        } else if (source.getBalanceCents() < request.amountCents()) {
            status = TransferStatus.FAILED;
            failureReason = "INSUFFICIENT_FUNDS";
        } else {
            source.debit(request.amountCents());
            destination.credit(request.amountCents());
        }

        TransferSettledEvent settlement = new TransferSettledEvent(
                UUID.randomUUID(),
                request.transferId(),
                status,
                failureReason,
                request.sourceAccountId(),
                request.destinationAccountId(),
                source == null ? null : source.getUserId(),
                destination == null ? null : destination.getUserId(),
                request.amountCents(),
                source == null ? null : source.getBalanceCents(),
                destination == null ? null : destination.getBalanceCents(),
                Instant.now()
        );
        processedEvents.save(new ProcessedEventEntity(request.eventId()));
        publishAfterCommit(settlement);
    }

    private void publishAfterCommit(TransferSettledEvent settlement) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    kafkaTemplate.send(
                            settlementTopic,
                            settlement.sourceAccountId().toString(),
                            objectMapper.writeValueAsString(settlement)
                    );
                } catch (JsonProcessingException exception) {
                    log.error("Unable to serialize settlement for transfer {}", settlement.transferId(), exception);
                }
            }
        });
    }
}
