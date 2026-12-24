package com.ganeum.account.repository.command;

import com.ganeum.account.entity.Account;
import com.ganeum.account.entity.SocialProvider;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByGuestTokenHash(byte[] guestTokenHash);

    Optional<Account> findByProviderAndProviderSubject(SocialProvider provider, String providerSubject);
}
