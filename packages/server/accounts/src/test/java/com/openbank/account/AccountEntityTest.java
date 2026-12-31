package com.openbank.account;

import com.openbank.account.domain.AccountEntity;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AccountEntityTest {

    @Test
    void debitReducesBalance() {
        AccountEntity account = new AccountEntity(UUID.randomUUID(), UUID.randomUUID(), "USD", 10_000);

        account.debit(2_500);

        assertEquals(7_500, account.getBalanceCents());
    }

    @Test
    void debitRejectsInsufficientFunds() {
        AccountEntity account = new AccountEntity(UUID.randomUUID(), UUID.randomUUID(), "USD", 1_000);

        assertThrows(IllegalStateException.class, () -> account.debit(1_001));
    }

    @Test
    void creditIncreasesBalance() {
        AccountEntity account = new AccountEntity(UUID.randomUUID(), UUID.randomUUID(), "USD", 1_000);

        account.credit(250);

        assertEquals(1_250, account.getBalanceCents());
    }
}
