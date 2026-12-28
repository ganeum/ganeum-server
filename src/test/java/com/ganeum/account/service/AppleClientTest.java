package com.ganeum.account.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ganeum.IdTokenIssuer;
import com.ganeum.SocialApiStub;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AppleClientTest {

    static final String BUNDLE_ID = "com.ganeum.ios";
    static final String APPLE_ISSUER = "https://appleid.apple.com";
    static final IdTokenIssuer APPLE = new IdTokenIssuer();

    final SocialApiStub appleApi = new SocialApiStub();
    final AppleClient appleClient = new AppleClient(
            appleApi.baseUrl() + SocialApiStub.APPLE_JWK_SET, Set.of(BUNDLE_ID), Duration.ofMillis(500));

    @BeforeEach
    void publishJwkSet() {
        appleApi.respond(SocialApiStub.APPLE_JWK_SET, 200, APPLE.jwkSetJson());
    }

    @AfterEach
    void stopStub() {
        appleApi.stop();
    }

    @Test
    @DisplayName("Apple이 우리 앱에 발급한 토큰이면 sub를 돌려준다")
    void returnsSubjectOfOurAppToken() {
        // given
        String idToken = issue(APPLE_ISSUER, BUNDLE_ID);

        // when
        String subject = appleClient.getProviderSubject(idToken);

        // then
        assertThat(subject).isEqualTo("apple-subject");
    }

    @ParameterizedTest
    @CsvSource({"https://appleid.apple.com, com.other.ios", "https://accounts.google.com, com.ganeum.ios"})
    @DisplayName("다른 앱에 발급했거나 발급자가 Apple이 아닌 토큰은 받지 않는다")
    void rejectsTokenOfAnotherAppOrIssuer(String issuer, String audience) {
        // given
        String idToken = issue(issuer, audience);

        // when, then
        assertThatThrownBy(() -> appleClient.getProviderSubject(idToken))
                .isInstanceOfSatisfying(
                        ApiException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.SOCIAL_TOKEN_INVALID));
    }

    @Test
    @DisplayName("Apple이 email_verified를 문자열로 보내도 인증된 이메일로 읽는다")
    void readsEmailVerifiedAsString() {
        // given
        String idToken = APPLE.issue(claims -> claims.issuer(APPLE_ISSUER)
                .audience(BUNDLE_ID)
                .subject("apple-subject")
                .claim("email", "relay@privaterelay.appleid.com")
                .claim("email_verified", "true"));

        // when
        Optional<String> email = appleClient.findVerifiedEmail(idToken);

        // then
        assertThat(email).contains("relay@privaterelay.appleid.com");
    }

    private static String issue(String issuer, String audience) {
        return APPLE.issue(claims -> claims.issuer(issuer).audience(audience).subject("apple-subject"));
    }
}
