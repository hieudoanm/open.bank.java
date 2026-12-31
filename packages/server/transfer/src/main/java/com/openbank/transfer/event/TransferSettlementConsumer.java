package com.openbank.transfer.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.openbank.common.event.TransferSettledEvent;
import com.openbank.transfer.service.TransferSettlementService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class TransferSettlementConsumer {

    private final ObjectMapper objectMapper;
    private final TransferSettlementService settlementService;

    public TransferSettlementConsumer(ObjectMapper objectMapper, TransferSettlementService settlementService) {
        this.objectMapper = objectMapper;
        this.settlementService = settlementService;
    }

    @KafkaListener(topics = "${openbank.kafka.transfer-settlement-topic}")
    public void consume(String payload) throws IOException {
        settlementService.settle(objectMapper.readValue(payload, TransferSettledEvent.class));
    }
}
