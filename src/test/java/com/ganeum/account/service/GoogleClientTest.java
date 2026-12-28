package com.ganeum.account.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ganeum.IdTokenIssuer;
import com.ganeum.SocialApiStub;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import com.nimbusds.jwt.JWTClaimsSet;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GoogleClientTest {

    static final String IOS_CLIENT_ID = "ios.apps.googleusercontent.com";
    static final String WEB_CLIENT_ID = "web.apps.googleusercontent.com";
    static final Duration TIMEOUT = Duration.ofMillis(500);
    static final IdTokenIssuer GOOGLE = new IdTokenIssuer();

    final SocialApiStub googleApi = new SocialApiStub();
    final GoogleClient googleClient = createClient(Set.of(IOS_CLIENT_ID, WEB_CLIENT_ID));

    @BeforeEach
    void publishJwkSet() {
        googleApi.respond(SocialApiStub.GOOGLE_JWK_SET, 200, GOOGLE.jwkSetJson());
    }

    @AfterEach
    void stopStub() {
        googleApi.stop();
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://accounts.google.com", "accounts.google.com"})
    @DisplayName("Google이 우리 앱에 발급한 토큰이면 sub를 돌려준다")
    void returnsSubjectOfOurAppToken(String issuer) {
        // given
        String idToken = issue(claims -> claims.issuer(issuer));

        // when
        String subject = googleClient.getProviderSubject(idToken);

        // then
        assertThat(subject).isEqualTo("google-subject");
    }

    @Test
    @DisplayName("다른 앱에 발급한 토큰은 받지 않는다")
    void rejectsTokenIssuedForAnotherApp() {
        // given
        String idToken = issue(claims -> claims.audience("other.apps.googleusercontent.com"));

        // when, then
        assertFailsWith(ErrorCode.SOCIAL_TOKEN_INVALID, () -> googleClient.getProviderSubject(idToken));
    }

    @Test
    @DisplayName("발급자가 Google이 아니면 받지 않는다")
    void rejectsAnotherIssuer() {
        // given
        String idToken = issue(claims -> claims.issuer("https://appleid.apple.com"));

        // when, then
        assertFailsWith(ErrorCode.SOCIAL_TOKEN_INVALID, () -> googleClient.getProviderSubject(idToken));
    }

    @Test
    @DisplayName("만료된 토큰은 받지 않는다")
    void rejectsExpiredToken() {
        // given
        String idToken =
                issue(claims -> claims.expirationTime(Date.from(Instant.now().minus(Duration.ofMinutes(2)))));

        // when, then
        assertFailsWith(ErrorCode.SOCIAL_TOKEN_INVALID, () -> googleClient.getProviderSubject(idToken));
    }

    @Test
    @DisplayName("키 이름이 같아도 Google의 키로 서명하지 않은 토큰은 받지 않는다")
    void rejectsForgedToken() {
        // given
        String forgedToken = new IdTokenIssuer().issue(GoogleClientTest::fillValidClaims);

        // when, then
        assertFailsWith(ErrorCode.SOCIAL_TOKEN_INVALID, () -> googleClient.getProviderSubject(forgedToken));
    }

    @Test
    @DisplayName("만료 시각이나 sub가 없으면 받지 않는다")
    void rejectsTokenWithoutExpiryOrSubject() {
        // given
        String withoutExpiry = issue(claims -> claims.expirationTime(null));
        String withoutSubject = issue(claims -> claims.subject(null));

        // when, then
        assertFailsWith(ErrorCode.SOCIAL_TOKEN_INVALID, () -> googleClient.getProviderSubject(withoutExpiry));
        assertFailsWith(ErrorCode.SOCIAL_TOKEN_INVALID, () -> googleClient.getProviderSubject(withoutSubject));
    }

    @Test
    @DisplayName("모르는 키로 서명한 토큰이 계속 와도 공개 키를 매번 다시 받지 않고, 맞는 토큰은 계속 받는다")
    void unknownKeysDoNotFloodGoogle() {
        // given
        String unknownKeyToken = new IdTokenIssuer("unknown-key").issue(GoogleClientTest::fillValidClaims);

        // when
        for (int attempt = 0; attempt < 10; attempt++) {
            assertThatThrownBy(() -> googleClient.getProviderSubject(unknownKeyToken))
                    .isInstanceOf(ApiException.class);
        }
        String subject = googleClient.getProviderSubject(issue(claims -> {}));

        // then
        assertThat(subject).isEqualTo("google-subject");
        assertThat(googleApi.receivedRequests()).hasSizeLessThanOrEqualTo(2);
    }

    @Test
    @DisplayName("JWT가 아닌 문자열은 틀린 토큰이다")
    void rejectsMalformedToken() {
        // when, then
        assertFailsWith(ErrorCode.SOCIAL_TOKEN_INVALID, () -> googleClient.getProviderSubject("not-a-jwt"));
    }

    @Test
    @DisplayName("공개 키를 받지 못하면 틀린 토큰이 아니라 Google의 장애로 본다")
    void missingJwkSetIsGoogleFailure() {
        // given
        googleApi.respond(SocialApiStub.GOOGLE_JWK_SET, 503, "{}");

        // when, then
        assertFailsWith(ErrorCode.SOCIAL_UNAVAILABLE, () -> googleClient.getProviderSubject(issue(claims -> {})));
    }

    @Test
    @DisplayName("Google이 제한 시간 안에 답하지 않으면 기다리지 않는다")
    void stopsWaitingForSlowGoogle() {
        // given
        googleApi.respondAfter(Duration.ofSeconds(5), SocialApiStub.GOOGLE_JWK_SET, 200, GOOGLE.jwkSetJson());

        // when, then
        long startedAt = System.nanoTime();
        assertFailsWith(ErrorCode.SOCIAL_UNAVAILABLE, () -> googleClient.getProviderSubject(issue(claims -> {})));

        assertThat(Duration.ofNanos(System.nanoTime() - startedAt)).isLessThan(Duration.ofSeconds(3));
    }

    @Test
    @DisplayName("클라이언트 ID를 설정하지 않으면 어떤 토큰도 받지 않는다")
    void rejectsEveryTokenWithoutClientIds() {
        // given
        GoogleClient unconfiguredClient = createClient(Set.of());

        // when, then
        assertFailsWith(ErrorCode.VALIDATION, () -> unconfiguredClient.getProviderSubject(issue(claims -> {})));
    }

    @Test
    @DisplayName("인증된 이메일만 돌려준다")
    void returnsOnlyVerifiedEmail() {
        // given
        String verified =
                issue(claims -> claims.claim("email", "bear@gmail.com").claim("email_verified", true));
        String unverified =
                issue(claims -> claims.claim("email", "bear@gmail.com").claim("email_verified", false));
        String withoutEmail = issue(claims -> {});

        // when
        Optional<String> verifiedEmail = googleClient.findVerifiedEmail(verified);
        Optional<String> unverifiedEmail = googleClient.findVerifiedEmail(unverified);
        Optional<String> missingEmail = googleClient.findVerifiedEmail(withoutEmail);

        // then
        assertThat(verifiedEmail).contains("bear@gmail.com");
        assertThat(unverifiedEmail).isEmpty();
        assertThat(missingEmail).isEmpty();
    }

    private GoogleClient createClient(Set<String> clientIds) {
        return new GoogleClient(googleApi.baseUrl() + SocialApiStub.GOOGLE_JWK_SET, clientIds, TIMEOUT);
    }

    private static String issue(Consumer<JWTClaimsSet.Builder> changes) {
        return GOOGLE.issue(claims -> {
            fillValidClaims(claims);
            changes.accept(claims);
        });
    }

    private static void fillValidClaims(JWTClaimsSet.Builder claims) {
        claims.issuer("https://accounts.google.com").audience(WEB_CLIENT_ID).subject("google-subject");
    }

    private static void assertFailsWith(ErrorCode errorCode, ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(
                        ApiException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(errorCode));
    }
}
