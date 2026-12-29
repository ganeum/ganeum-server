package com.ganeum.account.service;

import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.jwk.source.JWKSourceBuilder;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jose.util.DefaultResourceRetriever;
import java.net.MalformedURLException;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwtTypeValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.util.StringUtils;

@Slf4j
class IdTokenVerifier {

    private final Set<String> clientIds;
    private final NimbusJwtDecoder jwtDecoder;

    IdTokenVerifier(String jwkSetUri, Set<String> issuers, Set<String> clientIds, Duration timeout) {
        this.clientIds = clientIds;
        this.jwtDecoder = NimbusJwtDecoder.withJwkSource(createJwkSource(jwkSetUri, timeout))
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();
        // 제공자가 같은 키로 서명한, 만료 시각이 없는 다른 JWT를 막는다.
        JwtTimestampValidator expiryValidator = new JwtTimestampValidator();
        expiryValidator.setAllowEmptyExpiryClaim(false);
        jwtDecoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtTypeValidator.jwt(),
                expiryValidator,
                new JwtClaimValidator<String>("sub", StringUtils::hasText),
                new JwtClaimValidator<String>("iss", issuer -> issuer != null && issuers.contains(issuer)),
                // 다른 앱이 받은 ID 토큰으로 로그인하는 것을 막는다.
                new JwtClaimValidator<List<String>>(
                        "aud", audience -> audience != null && audience.stream().anyMatch(clientIds::contains))));
    }

    // 가짜 토큰이 계속 와도 공개 키를 30초에 두 번까지만 다시 받는다.
    private static JWKSource<SecurityContext> createJwkSource(String jwkSetUri, Duration timeout) {
        int timeoutMillis = Math.toIntExact(timeout.toMillis());
        try {
            return JWKSourceBuilder.create(
                            URI.create(jwkSetUri).toURL(), new DefaultResourceRetriever(timeoutMillis, timeoutMillis))
                    .refreshAheadCache(false)
                    .build();
        } catch (MalformedURLException exception) {
            throw new IllegalArgumentException("공개 키 주소가 잘못되었다: " + jwkSetUri, exception);
        }
    }

    Jwt verify(String idToken) {
        if (clientIds.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION, "아직 지원하지 않는 로그인 방법이에요.");
        }
        try {
            return jwtDecoder.decode(idToken);
        } catch (BadJwtException exception) {
            throw new ApiException(ErrorCode.SOCIAL_TOKEN_INVALID);
        } catch (JwtException exception) {
            // 401로 답하면 앱이 소셜 로그인을 되풀이한다.
            log.warn("ID 토큰의 공개 키를 받지 못했다: {}", exception.getMessage());
            throw new ApiException(ErrorCode.SOCIAL_UNAVAILABLE);
        }
    }

    Optional<String> findVerifiedEmail(String idToken) {
        Jwt verifiedToken = verify(idToken);
        if (!Boolean.TRUE.equals(verifiedToken.getClaimAsBoolean("email_verified"))) {
            return Optional.empty();
        }
        return Optional.ofNullable(verifiedToken.getClaimAsString("email"));
    }
}
