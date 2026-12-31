package com.openbank.account;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.openbank.account.domain.AccountEntity;
import com.openbank.account.repository.AccountRepository;
import com.openbank.account.repository.ProcessedEventRepository;
import com.openbank.account.service.AccountTransferProcessor;
import com.openbank.common.event.TransferRequestedEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccountTransferProcessorTest {

    @BeforeEach
    void initSynchronization() {
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void clearSynchronization() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    void missingLowerSortedSourceAccountFailsInsteadOfTreatingDestinationAsSource() {
        AccountRepository accounts = mock(AccountRepository.class);
        ProcessedEventRepository processedEvents = mock(ProcessedEventRepository.class);
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
        AccountTransferProcessor processor = new AccountTransferProcessor(
                accounts,
                processedEvents,
                kafkaTemplate,
                new ObjectMapper().findAndRegisterModules(),
                "openbank.transfer-settlements"
        );

        UUID sourceAccountId = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID destinationAccountId = UUID.fromString("00000000-0000-0000-0000-000000000002");
        AccountEntity destination = new AccountEntity(destinationAccountId, UUID.randomUUID(), "USD", 10_000);
        when(accounts.findByIdForUpdate(sourceAccountId)).thenReturn(Optional.empty());
        when(accounts.findByIdForUpdate(destinationAccountId)).thenReturn(Optional.of(destination));
        when(processedEvents.existsById(org.mockito.ArgumentMatchers.any())).thenReturn(false);

        TransferRequestedEvent request = new TransferRequestedEvent(
                UUID.randomUUID(),
                UUID.randomUUID(),
                sourceAccountId,
                destinationAccountId,
                500,
                "idem-key",
                UUID.randomUUID().toString(),
                Instant.now()
        );

        processor.process(request);
        for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
            synchronization.afterCommit();
        }

        ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(
                eq("openbank.transfer-settlements"),
                eq(sourceAccountId.toString()),
                payload.capture()
        );
        assertTrue(payload.getValue().contains("\"status\":\"failed\""));
        assertTrue(payload.getValue().contains("\"failureReason\":\"ACCOUNT_NOT_FOUND\""));
    }
}
