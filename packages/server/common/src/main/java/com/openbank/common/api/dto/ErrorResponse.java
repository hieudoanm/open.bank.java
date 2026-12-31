package com.openbank.common.api.dto;

import java.util.Map;

public record ErrorResponse(ErrorBody error) {

    public record ErrorBody(
            String code,
            String message,
            Map<String, String> details,
            String requestId
    ) {
    }
}
