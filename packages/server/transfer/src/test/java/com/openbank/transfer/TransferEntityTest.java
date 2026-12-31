package com.openbank.transfer;

import com.openbank.common.event.TransferStatus;
import com.openbank.transfer.domain.TransferEntity;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransferEntityTest {

    @Test
    void completedTransferIsTerminal() {
        TransferEntity transfer = new TransferEntity(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                1_000,
                "idem-key",
                "a".repeat(64)
        );

        transfer.markProcessing();
        transfer.markCompleted();

        assertEquals(TransferStatus.COMPLETED, transfer.getStatus());
        assertTrue(transfer.isTerminal());
    }

    @Test
    void failedTransferKeepsReason() {
        TransferEntity transfer = new TransferEntity(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                1_000,
                "idem-key",
                "a".repeat(64)
        );

        transfer.markFailed("INSUFFICIENT_FUNDS");

        assertEquals(TransferStatus.FAILED, transfer.getStatus());
        assertEquals("INSUFFICIENT_FUNDS", transfer.getFailureReason());
        assertTrue(transfer.isTerminal());
    }
}
