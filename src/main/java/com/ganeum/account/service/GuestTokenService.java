package com.ganeum.account.service;

import com.ganeum.account.AccountRole;
import com.ganeum.account.LoginAccount;
import com.ganeum.account.dto.GuestTokenResponse;
import com.ganeum.account.entity.Account;
import com.ganeum.account.repository.command.AccountRepository;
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

    // 같은 deviceId로 다시 불러도 기존 계정을 찾아 주지 않고 새 비회원 계정을 만든다.
    // 찾아 주면 deviceId만 알아낸 사람이 남의 계정으로 들어갈 수 있다.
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

    // 잠그지 않으면 같은 비회원 토큰으로 동시에 온 두 요청이 한 비회원 계정을 서로 다른 회원에게 넘길 수 있다.
    // 잠금은 부른 쪽의 트랜잭션이 끝날 때까지 유지되어야 하므로, 트랜잭션 없이 부르면 예외를 낸다.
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
