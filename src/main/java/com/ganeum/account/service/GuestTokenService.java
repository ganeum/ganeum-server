package com.ganeum.account.service;

import com.ganeum.account.AccountRole;
import com.ganeum.account.LoginAccount;
import com.ganeum.account.dto.GuestTokenResponse;
import com.ganeum.account.entity.Account;
import com.ganeum.account.repository.AccountRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GuestTokenService {

    static final String TOKEN_PREFIX = "gst_";
    static final Duration TOKEN_LIFETIME = Duration.ofDays(90);
    private static final int TOKEN_BYTES = 32;

    private final AccountRepository accountRepository;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * deviceId로 전부 관리하는건 탈취가능성이 있기에
     * 접속할때마다 새롭게 deviceId를 만듬
     * <p>
     * */
    @Transactional
    public GuestTokenResponse issueGuestToken(UUID deviceId) {
        String token = generateToken();
        Instant expiresAt = clock.instant().plus(TOKEN_LIFETIME);
        accountRepository.save(Account.createGuest(hashToken(token), deviceId, expiresAt));
        return new GuestTokenResponse(token, expiresAt);
    }

    // 만료되지 않은 비회원 토큰이면 그 계정을 돌려준다. 토큰 원문은 해시로 찾는다.
    @Transactional(readOnly = true)
    public Optional<LoginAccount> findAccountByValidToken(String token) {
        if (!token.startsWith(TOKEN_PREFIX)) {
            return Optional.empty();
        }
        return accountRepository
                .findByGuestTokenHash(hashToken(token))
                .filter(account -> account.getGuestExpiresAt().isAfter(clock.instant()))
                .map(account -> new LoginAccount(account.getId(), AccountRole.GUEST));
    }

    private String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return TOKEN_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static byte[] hashToken(String token) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
