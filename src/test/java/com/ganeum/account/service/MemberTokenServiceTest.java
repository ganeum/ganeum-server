package com.ganeum.account.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.account.dto.MemberTokens;
import com.ganeum.account.entity.RefreshToken;
import com.ganeum.account.repository.command.RefreshTokenRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class MemberTokenServiceTest extends IntegrationTestSupport {

    static final Long MEMBER_ID = 7L;

    @Autowired
    MemberTokenService memberTokenService;

    @Autowired
    RefreshTokenRepository refreshTokenRepository;

    @Test
    @DisplayName("refresh 토큰은 해시만 저장하고 30일 동안 유효하다")
    void storesOnlyRefreshTokenHashFor30Days() throws Exception {
        // given
        Instant beforeIssue = Instant.now();

        // when
        MemberTokens issuedTokens = memberTokenService.issueTokens(MEMBER_ID);

        // then
        RefreshToken savedRefreshToken = refreshTokenRepository.findAll().getFirst();
        assertThat(issuedTokens.refreshToken()).startsWith("rt_").hasSizeGreaterThan(40);
        assertThat(savedRefreshToken.getTokenHash()).isEqualTo(sha256(issuedTokens.refreshToken()));
        assertThat(savedRefreshToken.getAccountId()).isEqualTo(MEMBER_ID);
        assertThat(savedRefreshToken.getExpiresAt())
                .isBetween(
                        beforeIssue.plus(Duration.ofDays(30)).minusSeconds(1),
                        Instant.now().plus(Duration.ofDays(30)).plusSeconds(1));
    }

    @Test
    @DisplayName("따로 로그인하면 refresh 토큰의 묶음이 서로 다르다")
    void eachLoginStartsItsOwnFamily() {
        // when
        memberTokenService.issueTokens(MEMBER_ID);
        memberTokenService.issueTokens(MEMBER_ID);

        // then
        List<RefreshToken> savedTokens = refreshTokenRepository.findAll();
        assertThat(savedTokens).hasSize(2).extracting(RefreshToken::getFamilyId).doesNotHaveDuplicates();
    }

    private static byte[] sha256(String token) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
    }
}
