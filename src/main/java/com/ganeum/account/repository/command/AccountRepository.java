package com.ganeum.account.repository.command;

import com.ganeum.account.entity.Account;
import com.ganeum.account.entity.SocialProvider;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByGuestTokenHash(byte[] guestTokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT account FROM Account account WHERE account.guestTokenHash = :guestTokenHash")
    Optional<Account> findByGuestTokenHashForUpdate(byte[] guestTokenHash);

    boolean existsByProviderAndProviderSubject(SocialProvider provider, String providerSubject);

    Optional<Account> findByProviderAndProviderSubject(SocialProvider provider, String providerSubject);
}
