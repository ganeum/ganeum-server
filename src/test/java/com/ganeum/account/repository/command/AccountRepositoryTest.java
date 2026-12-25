package com.ganeum.account.repository.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.account.entity.Account;
import com.ganeum.account.entity.AccountKind;
import com.ganeum.account.entity.Plan;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

class AccountRepositoryTest extends IntegrationTestSupport {

    @Autowired
    AccountRepository accountRepository;

    @Test
    void savesGuestWithDefaults() {
        // given
        byte[] tokenHash = new byte[32];
        tokenHash[31] = 7;
        UUID deviceUuid = UUID.fromString("5b2e8c1a-0000-4000-8000-000000000001");
        Instant expiresAt = Instant.parse("2027-02-22T01:00:00.123Z");

        // when
        Long id = accountRepository
                .save(Account.createGuest(tokenHash, deviceUuid, expiresAt))
                .getId();
        Account saved = accountRepository.findById(id).orElseThrow();

        // then
        assertThat(accountRepository.count()).isEqualTo(1);
        assertThat(saved.getKind()).isEqualTo(AccountKind.GUEST);
        assertThat(saved.getPlan()).isEqualTo(Plan.FREE);
        assertThat(saved.getDefaultRegion()).isEqualTo("NATIONAL");
        assertThat(saved.getGuestTokenHash()).isEqualTo(tokenHash);
        assertThat(saved.getDeviceUuid()).isEqualTo(deviceUuid);
        assertThat(saved.getGuestExpiresAt()).isEqualTo(expiresAt);
        assertThat(saved.getGuestTurnsUsed()).isZero();
        assertThat(saved.getCreatedAt()).isNotNull();
    }

    @Test
    void rejectsSameGuestTokenHashTwice() {
        // given
        byte[] tokenHash = new byte[32];
        accountRepository.saveAndFlush(Account.createGuest(tokenHash, UUID.randomUUID(), Instant.now()));

        // when, then
        assertThatThrownBy(() -> accountRepository.saveAndFlush(
                        Account.createGuest(tokenHash.clone(), UUID.randomUUID(), Instant.now())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
