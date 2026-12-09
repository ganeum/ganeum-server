package com.ganeum.account.service;

import com.ganeum.account.AccountRole;
import com.ganeum.account.LoginAccount;
import com.ganeum.account.dto.GuestTokenResponse;
import com.ganeum.account.entity.Account;
import com.ganeum.account.repository.command.AccountRepository;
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

    // deviceId로 기존 계정을 찾아 주면 deviceId만 알아도 남의 계정을 가져갈 수 있어서, 부를 때마다 새 비회원 계정을 만든다.
    @Transactional
    public GuestTokenResponse issueGuestToken(UUID deviceId) {
        String token = generateToken();
        Instant expiresAt = clock.instant().plus(TOKEN_LIFETIME);
        accountRepository.save(Account.createGuest(hashToken(token), deviceId, expiresAt));
        return new GuestTokenResponse(token, expiresAt);
    }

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
        byte[] randomBytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(randomBytes);
        return TOKEN_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    private static byte[] hashToken(String token) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
