package com.openbank.auth.api;

import java.util.UUID;

public record AuthResponse(
        UUID userId,
        UUID accountId,
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn
) {
}
