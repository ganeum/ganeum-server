package com.ganeum;

import static com.ganeum.global.jooq.Tables.ACCOUNT;
import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.account.entity.Account;
import com.ganeum.account.repository.command.AccountRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

class JpaJooqTransactionTest extends IntegrationTestSupport {

    @Autowired
    TransactionTemplate transactionTemplate;

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    EntityManager entityManager;

    @Test
    void jooqSharesJpaTransactionButSeesPendingChangesOnlyAfterFlush() {
        transactionTemplate.executeWithoutResult(transactionStatus -> {
            // when: JPA로 저장한다
            Account account = accountRepository.save(
                    Account.createGuest(new byte[32], UUID.randomUUID(), Instant.parse("2027-01-01T00:00:00Z")));

            // then
            assertThat(dslContext.fetchCount(ACCOUNT)).isEqualTo(1);

            // when: JPA로 지우고 아직 flush하지 않는다
            accountRepository.delete(account);

            // then
            assertThat(dslContext.fetchCount(ACCOUNT)).isEqualTo(1);

            // when: flush한다
            entityManager.flush();

            // then
            assertThat(dslContext.fetchCount(ACCOUNT)).isZero();

            transactionStatus.setRollbackOnly();
        });
    }
}
