package com.openbank.transfer.service;

import com.openbank.common.event.TransferSettledEvent;
import com.openbank.common.event.TransferStatus;
import com.openbank.transfer.domain.ProcessedEventEntity;
import com.openbank.transfer.domain.TransferEntity;
import com.openbank.transfer.repository.ProcessedEventRepository;
import com.openbank.transfer.repository.TransferRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransferSettlementService {

    private final TransferRepository transfers;
    private final ProcessedEventRepository processedEvents;

    public TransferSettlementService(TransferRepository transfers, ProcessedEventRepository processedEvents) {
        this.transfers = transfers;
        this.processedEvents = processedEvents;
    }

    @Transactional
    public void settle(TransferSettledEvent event) {
        if (processedEvents.existsById(event.eventId())) {
            return;
        }
        TransferEntity transfer = transfers.findById(event.transferId())
                .orElseThrow(() -> new IllegalStateException("Transfer not found: " + event.transferId()));
        if (!transfer.isTerminal()) {
            transfer.markProcessing();
            if (event.status() == TransferStatus.COMPLETED) {
                transfer.markCompleted();
            } else {
                transfer.markFailed(event.failureReason());
            }
        }
        processedEvents.save(new ProcessedEventEntity(event.eventId()));
    }
}
