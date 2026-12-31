package com.openbank.transfer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.openbank.transfer.api.TransferRequest;
import com.openbank.transfer.api.TransferResponse;
import com.openbank.transfer.domain.TransferEntity;
import com.openbank.transfer.repository.TransferRepository;
import com.openbank.transfer.service.AccountClient;
import com.openbank.transfer.service.TransferService;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TransferServiceTest {

    @Test
    void idempotentReplayReturnsExistingTransferBeforeBalanceValidation() {
        TransferRepository transfers = mock(TransferRepository.class);
        AccountClient accountClient = mock(AccountClient.class);
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
        TransferService service = new TransferService(
                transfers,
                accountClient,
                kafkaTemplate,
                new ObjectMapper(),
                "openbank.transfer-requests"
        );

        UUID userId = UUID.randomUUID();
        UUID sourceAccountId = UUID.randomUUID();
        UUID destinationAccountId = UUID.randomUUID();
        UUID destinationUserId = UUID.randomUUID();
        long amountCents = 1_000;
        String payloadHash = sha256(userId + ":" + destinationAccountId + ":" + amountCents);
        TransferEntity existing = new TransferEntity(
                sourceAccountId,
                userId,
                destinationAccountId,
                destinationUserId,
                amountCents,
                "repeat-key",
                payloadHash
        );
        when(transfers.findByIdempotencyKey("repeat-key")).thenReturn(Optional.of(existing));

        TransferResponse response = service.initiate(
                userId,
                new TransferRequest(destinationAccountId, amountCents),
                "repeat-key"
        );

        assertEquals(existing.getId(), response.transferId());
        verifyNoInteractions(accountClient);
        verifyNoInteractions(kafkaTemplate);
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
