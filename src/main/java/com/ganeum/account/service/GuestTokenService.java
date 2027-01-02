package com.ganeum.account.service;

import com.ganeum.account.AccountRole;
import com.ganeum.account.LoginAccount;
import com.ganeum.account.dto.GuestTokenResponse;
import com.ganeum.account.entity.Account;
import com.ganeum.account.repository.command.AccountRepository;
import com.ganeum.global.token.OpaqueToken;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GuestTokenService {

    public static final String GUEST_TOKEN_PREFIX = "gst_";
    static final Duration GUEST_TOKEN_LIFETIME = Duration.ofDays(90);

    private final AccountRepository accountRepository;
    private final Clock clock;

    // deviceId로 기존 계정을 찾아 주면 남의 계정에 들어갈 수 있다.
    @Transactional
    public GuestTokenResponse issueGuestToken(UUID deviceId) {
        String guestToken = OpaqueToken.generate(GUEST_TOKEN_PREFIX);
        Instant expiresAt = clock.instant().plus(GUEST_TOKEN_LIFETIME);
        accountRepository.save(Account.createGuest(OpaqueToken.hash(guestToken), deviceId, expiresAt));
        return new GuestTokenResponse(guestToken, expiresAt);
    }

    @Transactional(readOnly = true)
    public Optional<LoginAccount> findAccountByValidToken(String guestToken) {
        return accountRepository
                .findByGuestTokenHash(OpaqueToken.hash(guestToken))
                .filter(account -> account.getGuestExpiresAt().isAfter(clock.instant()))
                .map(account -> new LoginAccount(account.getId(), AccountRole.GUEST));
    }

    // 같은 비회원 토큰으로 동시에 가입해 한 계정이 두 회원에게 넘어가는 것을 막는다.
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Account> findValidGuestForUpdate(String guestToken) {
        if (guestToken == null) {
            return Optional.empty();
        }
        return accountRepository
                .findByGuestTokenHashForUpdate(OpaqueToken.hash(guestToken))
                .filter(account -> account.getGuestExpiresAt().isAfter(clock.instant()));
    }
}
