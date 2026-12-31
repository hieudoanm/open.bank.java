package com.openbank.transfer.api;

import com.openbank.common.config.AuthPrincipal;
import com.openbank.transfer.service.TransferService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @PostMapping("/api/v1/transfers")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public TransferResponse initiate(
            @AuthenticationPrincipal AuthPrincipal principal,
            @Valid @RequestBody TransferRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey
    ) {
        return transferService.initiate(principal.userId(), request, idempotencyKey);
    }

    @GetMapping("/api/v1/transfers/{transferId}")
    public TransferResponse get(@AuthenticationPrincipal AuthPrincipal principal, @PathVariable UUID transferId) {
        return transferService.getOwnedTransfer(principal.userId(), transferId);
    }

    @GetMapping({"/healthz", "/readyz"})
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
