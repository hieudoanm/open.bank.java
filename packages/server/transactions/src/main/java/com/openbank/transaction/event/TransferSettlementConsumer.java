package com.openbank.transaction.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.openbank.common.event.TransferSettledEvent;
import com.openbank.transaction.service.TransactionProjectionService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class TransferSettlementConsumer {

    private final ObjectMapper objectMapper;
    private final TransactionProjectionService projectionService;

    public TransferSettlementConsumer(ObjectMapper objectMapper, TransactionProjectionService projectionService) {
        this.objectMapper = objectMapper;
        this.projectionService = projectionService;
    }

    @KafkaListener(topics = "${openbank.kafka.transfer-settlement-topic}")
    public void consume(String payload) throws IOException {
        projectionService.project(objectMapper.readValue(payload, TransferSettledEvent.class));
    }
}
