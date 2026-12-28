package com.ganeum.account.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.ganeum.account.entity.SocialProvider;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;
import java.util.function.Function;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriBuilder;

/** 앱이 카카오 SDK에서 받은 access 토큰으로 카카오에 회원번호와 이메일을 물어본다. */
@Slf4j
@Component
public class KakaoClient implements SocialClient {

    private final RestClient restClient;
    private final long appId;

    public KakaoClient(
            @Value("${ganeum.kakao.base-url}") String baseUrl,
            @Value("${ganeum.kakao.app-id}") long appId,
            @Value("${ganeum.kakao.timeout}") Duration timeout) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(timeout).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(timeout);
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
        this.appId = appId;
    }

    @Override
    public SocialProvider provider() {
        return SocialProvider.KAKAO;
    }

    @Override
    public String getProviderSubject(String accessToken) {
        TokenInfo tokenInfo =
                get(uriBuilder -> uriBuilder.path("/v1/user/access_token_info").build(), accessToken, TokenInfo.class);
        // 카카오는 다른 앱에서 발급한 토큰도 유효하다고 답한다.
        if (tokenInfo.appId() != appId) {
            log.warn("다른 카카오 앱에서 발급한 토큰: app_id={}", tokenInfo.appId());
            throw new ApiException(ErrorCode.SOCIAL_TOKEN_INVALID);
        }
        return Long.toString(tokenInfo.memberNumber());
    }

    @Override
    public Optional<String> findVerifiedEmail(String accessToken) {
        UserInfo userInfo = get(
                uriBuilder -> uriBuilder
                        .path("/v2/user/me")
                        .queryParam("property_keys", "{propertyKeys}")
                        .build("[\"kakao_account.email\"]"),
                accessToken,
                UserInfo.class);
        return Optional.ofNullable(userInfo.kakaoAccount())
                .filter(KakaoAccount::hasVerifiedEmail)
                .map(KakaoAccount::email);
    }

    private <T> T get(Function<UriBuilder, URI> uri, String accessToken, Class<T> responseType) {
        try {
            T responseBody = restClient
                    .get()
                    .uri(uri)
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .retrieve()
                    .body(responseType);
            if (responseBody == null) {
                throw new RestClientException("응답 본문이 비어 있다");
            }
            return responseBody;
        } catch (HttpClientErrorException.Unauthorized exception) {
            throw new ApiException(ErrorCode.SOCIAL_TOKEN_INVALID);
        } catch (RestClientException exception) {
            // 카카오는 내부 장애도 400(code -1)으로 알린다. 토큰이 틀렸다는 응답은 401뿐이다.
            log.warn("카카오 API 호출 실패: {}", exception.getMessage());
            throw new ApiException(ErrorCode.SOCIAL_UNAVAILABLE);
        }
    }

    private record TokenInfo(
            @JsonProperty("id") long memberNumber,
            @JsonProperty("app_id") long appId) {}

    private record UserInfo(@JsonProperty("kakao_account") KakaoAccount kakaoAccount) {}

    // 사용자가 이메일 제공에 동의하지 않으면 모든 필드가 빠져서 온다.
    private record KakaoAccount(
            String email,
            @JsonProperty("is_email_valid") Boolean emailValid,
            @JsonProperty("is_email_verified") Boolean emailVerified) {

        boolean hasVerifiedEmail() {
            return Boolean.TRUE.equals(emailValid) && Boolean.TRUE.equals(emailVerified);
        }
    }
}
