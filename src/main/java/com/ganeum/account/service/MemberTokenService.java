package com.ganeum.account.service;

import com.ganeum.account.dto.MemberTokens;
import com.ganeum.account.entity.RefreshToken;
import com.ganeum.account.repository.command.RefreshTokenRepository;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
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
        return issueTokens(accountId, UUID.randomUUID());
    }

    // 이미 쓴 토큰이면 묶음을 폐기한 뒤 예외를 던진다. noRollbackFor를 빼면 그 폐기까지 취소된다.
    @Transactional(noRollbackFor = ApiException.class)
    public MemberTokens refreshTokens(String refreshToken) {
        // 잠그지 않으면 같은 토큰으로 동시에 온 요청이 모두 새 토큰을 받는다.
        RefreshToken savedToken = refreshTokenRepository
                .findByTokenHashForUpdate(OpaqueToken.hash(refreshToken))
                .orElseThrow(MemberTokenService::loginRequired);
        Instant now = clock.instant();
        if (savedToken.isUsed() && !savedToken.isRevoked()) {
            log.warn("이미 쓴 refresh 토큰이 다시 들어와 묶음을 폐기한다: accountId={}", savedToken.getAccountId());
            refreshTokenRepository.revokeFamily(savedToken.getFamilyId(), now);
            throw loginRequired();
        }
        if (savedToken.isRevoked() || savedToken.isExpiredAt(now)) {
            throw loginRequired();
        }
        savedToken.markUsed(now);
        return issueTokens(savedToken.getAccountId(), savedToken.getFamilyId());
    }

    private MemberTokens issueTokens(Long accountId, UUID familyId) {
        String refreshToken = OpaqueToken.generate(REFRESH_TOKEN_PREFIX);
        refreshTokenRepository.save(RefreshToken.create(
                accountId,
                OpaqueToken.hash(refreshToken),
                familyId,
                clock.instant().plus(REFRESH_TOKEN_LIFETIME)));
        return new MemberTokens(accessTokenService.issueAccessToken(accountId), refreshToken);
    }

    private static ApiException loginRequired() {
        return new ApiException(ErrorCode.UNAUTHENTICATED);
    }
}
