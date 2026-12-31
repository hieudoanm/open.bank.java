package com.openbank.account.service;

import com.openbank.account.domain.AccountEntity;
import com.openbank.account.domain.ProcessedEventEntity;
import com.openbank.account.repository.AccountRepository;
import com.openbank.account.repository.ProcessedEventRepository;
import com.openbank.common.event.UserCreatedEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountProvisioningService {

    private final AccountRepository accounts;
    private final ProcessedEventRepository processedEvents;
    private final long openingBalanceCents;
    private final String currency;

    public AccountProvisioningService(
            AccountRepository accounts,
            ProcessedEventRepository processedEvents,
            @Value("${openbank.accounts.opening-balance-cents:100000}") long openingBalanceCents,
            @Value("${openbank.accounts.currency:USD}") String currency
    ) {
        this.accounts = accounts;
        this.processedEvents = processedEvents;
        this.openingBalanceCents = openingBalanceCents;
        this.currency = currency;
    }

    @Transactional
    public void provision(UserCreatedEvent event) {
        if (processedEvents.existsById(event.eventId())) {
            return;
        }
        if (!accounts.existsByUserId(event.userId())) {
            accounts.save(new AccountEntity(event.accountId(), event.userId(), currency, openingBalanceCents));
        }
        processedEvents.save(new ProcessedEventEntity(event.eventId()));
    }
}
