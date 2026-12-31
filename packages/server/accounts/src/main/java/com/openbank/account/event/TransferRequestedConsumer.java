package com.openbank.account.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.openbank.account.service.AccountTransferProcessor;
import com.openbank.common.event.TransferRequestedEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class TransferRequestedConsumer {

    private final ObjectMapper objectMapper;
    private final AccountTransferProcessor processor;

    public TransferRequestedConsumer(ObjectMapper objectMapper, AccountTransferProcessor processor) {
        this.objectMapper = objectMapper;
        this.processor = processor;
    }

    @KafkaListener(topics = "${openbank.kafka.transfer-request-topic}")
    public void consume(String payload) throws IOException {
        processor.process(objectMapper.readValue(payload, TransferRequestedEvent.class));
    }
}
