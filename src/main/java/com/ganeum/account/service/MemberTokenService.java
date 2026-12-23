package com.ganeum.account.service;

import com.ganeum.account.dto.MemberTokens;
import com.ganeum.account.entity.RefreshToken;
import com.ganeum.account.repository.command.RefreshTokenRepository;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberTokenService {

    static final String REFRESH_TOKEN_PREFIX = "rt_";
    static final Duration REFRESH_TOKEN_LIFETIME = Duration.ofDays(30);

    private final AccessTokenService accessTokenService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final Clock clock;

    @Transactional
    public MemberTokens issueTokens(Long accountId) {
        String refreshToken = OpaqueToken.generate(REFRESH_TOKEN_PREFIX);
        refreshTokenRepository.save(RefreshToken.create(
                accountId,
                OpaqueToken.hash(refreshToken),
                UUID.randomUUID(),
                clock.instant().plus(REFRESH_TOKEN_LIFETIME)));
        return new MemberTokens(accessTokenService.issueAccessToken(accountId), refreshToken);
    }
}
