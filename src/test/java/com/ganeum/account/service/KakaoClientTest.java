package com.ganeum.account.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ganeum.SocialApiStub;
import com.ganeum.SocialApiStub.ReceivedRequest;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import java.time.Duration;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class KakaoClientTest {

    static final long APP_ID = 1234L;
    static final String TOKEN = "kakao-access-token";

    final SocialApiStub kakaoApi = new SocialApiStub();
    final KakaoClient kakaoClient = new KakaoClient(kakaoApi.baseUrl(), APP_ID, Duration.ofMillis(500));

    @AfterEach
    void stopStub() {
        kakaoApi.stop();
    }

    @Test
    @DisplayName("우리 앱에서 발급한 토큰이면 회원번호를 돌려준다")
    void returnsMemberNumberOfOurAppToken() {
        // given
        kakaoApi.respond(SocialApiStub.KAKAO_TOKEN_INFO, 200, """
                {"id": 4123456789, "expires_in": 7199, "app_id": 1234}
                """);

        // when
        String memberNumber = kakaoClient.getProviderSubject(TOKEN);

        // then
        assertThat(memberNumber).isEqualTo("4123456789");
        assertThat(kakaoApi.receivedRequests())
                .containsExactly(new ReceivedRequest(SocialApiStub.KAKAO_TOKEN_INFO, null, "Bearer " + TOKEN));
    }

    @Test
    @DisplayName("유효해도 다른 카카오 앱에서 발급한 토큰은 받지 않는다")
    void rejectsTokenIssuedForAnotherApp() {
        // given
        kakaoApi.respond(SocialApiStub.KAKAO_TOKEN_INFO, 200, """
                {"id": 4123456789, "expires_in": 7199, "app_id": 9999}
                """);

        // when, then
        assertFailsWith(ErrorCode.SOCIAL_TOKEN_INVALID, () -> kakaoClient.getProviderSubject(TOKEN));
    }

    @Test
    @DisplayName("카카오가 401로 답하면 틀린 토큰이다")
    void unauthorizedMeansInvalidToken() {
        // given
        kakaoApi.respond(SocialApiStub.KAKAO_TOKEN_INFO, 401, """
                {"msg": "this access token does not exist", "code": -401}
                """);

        // when, then
        assertFailsWith(ErrorCode.SOCIAL_TOKEN_INVALID, () -> kakaoClient.getProviderSubject(TOKEN));
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({"400, -1", "400, -10", "503, -9798", "500, -1"})
    @DisplayName("카카오의 장애나 호출 한도 초과를 틀린 토큰으로 답하지 않는다")
    void kakaoFailureIsNotInvalidToken(int status, int kakaoCode) {
        // given
        kakaoApi.respond(SocialApiStub.KAKAO_TOKEN_INFO, status, """
                {"msg": "failed", "code": %d}
                """.formatted(kakaoCode));

        // when, then
        assertFailsWith(ErrorCode.SOCIAL_UNAVAILABLE, () -> kakaoClient.getProviderSubject(TOKEN));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{}", "<html>점검 중</html>"})
    @DisplayName("회원번호를 읽을 수 없는 응답은 카카오의 장애로 본다")
    void unreadableResponseIsKakaoFailure(String responseBody) {
        // given
        kakaoApi.respond(SocialApiStub.KAKAO_TOKEN_INFO, 200, responseBody);

        // when, then
        assertFailsWith(ErrorCode.SOCIAL_UNAVAILABLE, () -> kakaoClient.getProviderSubject(TOKEN));
    }

    @Test
    @DisplayName("카카오가 제한 시간 안에 답하지 않으면 기다리지 않는다")
    void stopsWaitingForSlowKakao() {
        // given
        kakaoApi.respondAfter(Duration.ofSeconds(5), SocialApiStub.KAKAO_TOKEN_INFO, 200, """
                {"id": 4123456789, "app_id": 1234}
                """);

        // when, then
        long startedAt = System.nanoTime();
        assertFailsWith(ErrorCode.SOCIAL_UNAVAILABLE, () -> kakaoClient.getProviderSubject(TOKEN));

        assertThat(Duration.ofNanos(System.nanoTime() - startedAt)).isLessThan(Duration.ofSeconds(3));
    }

    @Test
    @DisplayName("카카오에 연결하지 못하면 카카오의 장애로 본다")
    void connectionFailureIsKakaoFailure() {
        // given
        kakaoApi.stop();

        // when, then
        assertFailsWith(ErrorCode.SOCIAL_UNAVAILABLE, () -> kakaoClient.getProviderSubject(TOKEN));
    }

    @Test
    @DisplayName("인증된 이메일을 돌려준다")
    void returnsVerifiedEmail() {
        // given
        kakaoApi.respond(SocialApiStub.KAKAO_USER_INFO, 200, """
                {"id": 4123456789, "kakao_account": {
                  "email": "bear@kakao.com", "is_email_valid": true, "is_email_verified": true}}
                """);

        // when
        Optional<String> email = kakaoClient.findVerifiedEmail(TOKEN);

        // then
        assertThat(email).contains("bear@kakao.com");
        assertThat(kakaoApi.receivedRequests())
                .containsExactly(new ReceivedRequest(
                        SocialApiStub.KAKAO_USER_INFO, "property_keys=[\"kakao_account.email\"]", "Bearer " + TOKEN));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"id\": 1}",
                "{\"id\": 1, \"kakao_account\": {\"email_needs_agreement\": true}}",
                "{\"id\": 1, \"kakao_account\": {\"email\": \"a@b.c\", \"is_email_valid\": true, \"is_email_verified\": false}}",
                "{\"id\": 1, \"kakao_account\": {\"email\": \"a@b.c\", \"is_email_valid\": false, \"is_email_verified\": true}}"
            })
    @DisplayName("동의하지 않았거나 인증되지 않은 이메일은 쓰지 않는다")
    void ignoresMissingOrUnverifiedEmail(String responseBody) {
        // given
        kakaoApi.respond(SocialApiStub.KAKAO_USER_INFO, 200, responseBody);

        // when
        Optional<String> email = kakaoClient.findVerifiedEmail(TOKEN);

        // then
        assertThat(email).isEmpty();
    }

    private static void assertFailsWith(ErrorCode errorCode, ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(
                        ApiException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(errorCode));
    }
}
