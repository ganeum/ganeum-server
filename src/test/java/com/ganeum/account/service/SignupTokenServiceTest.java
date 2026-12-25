package com.ganeum.account.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.account.LoginAccount;
import com.ganeum.account.entity.SocialProvider;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

class SignupTokenServiceTest {

    static final String JWT_SECRET = "ganeum-test-jwt-secret-at-least-32-bytes";
    static final Instant NOW = Instant.parse("2026-12-25T00:00:00Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    final SignupTokenService signupTokenService = new SignupTokenService(CLOCK, JWT_SECRET);

    @Test
    @DisplayName("가입에 필요한 소셜 계정 정보를 담고 10분 뒤에 만료된다")
    void carriesSocialAccountForTenMinutes() {
        // when
        String signupToken =
                signupTokenService.issueSignupToken(SocialProvider.KAKAO, "4123456789", Optional.of("bear@kakao.com"));

        // then
        assertThat(signupToken).startsWith("sut_");
        Jwt jwt = decode(signupToken);
        assertThat(jwt.getHeaders()).containsEntry("typ", "signup+jwt");
        assertThat(jwt.getSubject()).isEqualTo("4123456789");
        assertThat(jwt.getClaimAsString("provider")).isEqualTo("KAKAO");
        assertThat(jwt.getClaimAsString("email")).isEqualTo("bear@kakao.com");
        assertThat(jwt.getExpiresAt()).isEqualTo(Instant.parse("2026-12-25T00:10:00Z"));
    }

    @Test
    @DisplayName("가입용 토큰에서 sut_를 떼어도 access 토큰으로 쓸 수 없다")
    void isNotAccessToken() {
        // given
        String signupToken = signupTokenService.issueSignupToken(SocialProvider.KAKAO, "7", Optional.empty());
        AccessTokenService accessTokenService = new AccessTokenService(CLOCK, JWT_SECRET);

        // when
        Optional<LoginAccount> accountOfAccessToken =
                accessTokenService.findAccountByValidToken(accessTokenService.issueAccessToken(7L));
        Optional<LoginAccount> accountOfSignupToken =
                accessTokenService.findAccountByValidToken(signupToken.substring("sut_".length()));

        // then
        assertThat(accountOfAccessToken).isPresent();
        assertThat(accountOfSignupToken).isEmpty();
    }

    private static Jwt decode(String signupToken) {
        NimbusJwtDecoder jwtDecoder = NimbusJwtDecoder.withSecretKey(
                        new SecretKeySpec(JWT_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"))
                .validateType(false)
                .build();
        jwtDecoder.setJwtValidator(jwt -> OAuth2TokenValidatorResult.success());
        return jwtDecoder.decode(signupToken.substring("sut_".length()));
    }
}
