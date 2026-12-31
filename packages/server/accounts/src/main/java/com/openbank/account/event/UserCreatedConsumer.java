package com.openbank.account.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.openbank.account.service.AccountProvisioningService;
import com.openbank.common.event.UserCreatedEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class UserCreatedConsumer {

    private final ObjectMapper objectMapper;
    private final AccountProvisioningService provisioningService;

    public UserCreatedConsumer(ObjectMapper objectMapper, AccountProvisioningService provisioningService) {
        this.objectMapper = objectMapper;
        this.provisioningService = provisioningService;
    }

    @KafkaListener(topics = "${openbank.kafka.user-topic}")
    public void consume(String payload) throws IOException {
        provisioningService.provision(objectMapper.readValue(payload, UserCreatedEvent.class));
    }
}
