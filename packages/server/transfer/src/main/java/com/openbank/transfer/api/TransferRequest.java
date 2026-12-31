package com.openbank.transfer.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.UUID;

public record TransferRequest(
        @NotNull UUID destinationAccountId,
        @Positive @Max(9_999_999_999L) long amountCents
) {
}
