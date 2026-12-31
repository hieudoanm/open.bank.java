package com.openbank.transaction.service;

import com.openbank.common.event.TransferSettledEvent;
import com.openbank.common.event.TransferStatus;
import com.openbank.transaction.domain.ProcessedEventEntity;
import com.openbank.transaction.domain.TransactionEntryEntity;
import com.openbank.transaction.domain.TransactionType;
import com.openbank.transaction.repository.ProcessedEventRepository;
import com.openbank.transaction.repository.TransactionEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransactionProjectionService {

    private final TransactionEntryRepository entries;
    private final ProcessedEventRepository processedEvents;

    public TransactionProjectionService(TransactionEntryRepository entries, ProcessedEventRepository processedEvents) {
        this.entries = entries;
        this.processedEvents = processedEvents;
    }

    @Transactional
    public void project(TransferSettledEvent event) {
        if (processedEvents.existsById(event.eventId())) {
            return;
        }
        if (event.status() == TransferStatus.COMPLETED
                && event.sourceUserId() != null
                && event.destinationUserId() != null
                && event.sourceBalanceAfterCents() != null
                && event.destinationBalanceAfterCents() != null) {
            entries.save(new TransactionEntryEntity(
                    event.sourceAccountId(),
                    event.sourceUserId(),
                    event.transferId(),
                    event.destinationAccountId(),
                    TransactionType.DEBIT,
                    event.status(),
                    event.amountCents(),
                    event.sourceBalanceAfterCents(),
                    event.occurredAt()
            ));
            entries.save(new TransactionEntryEntity(
                    event.destinationAccountId(),
                    event.destinationUserId(),
                    event.transferId(),
                    event.sourceAccountId(),
                    TransactionType.CREDIT,
                    event.status(),
                    event.amountCents(),
                    event.destinationBalanceAfterCents(),
                    event.occurredAt()
            ));
        }
        processedEvents.save(new ProcessedEventEntity(event.eventId()));
    }
}
