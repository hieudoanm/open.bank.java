package com.openbank.common.event;

import java.time.Instant;
import java.util.UUID;

public record UserCreatedEvent(
        UUID eventId,
        UUID userId,
        UUID accountId,
        String email,
        Instant occurredAt
) {
}
