package com.ganeum.account.service;

import com.ganeum.account.AccountRole;
import com.ganeum.account.LoginAccount;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwtTypeValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

@Service
public class AccessTokenService {

    static final Duration ACCESS_TOKEN_LIFETIME = Duration.ofHours(1);

    private final Clock clock;
    private final JwtEncoder jwtEncoder;
    private final NimbusJwtDecoder jwtDecoder;

    public AccessTokenService(Clock clock, @Value("${ganeum.jwt-secret}") String jwtSecret) {
        SecretKey signingKey = new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.clock = clock;
        this.jwtEncoder = NimbusJwtEncoder.withSecretKey(signingKey)
                .algorithm(MacAlgorithm.HS256)
                .build();
        this.jwtDecoder = NimbusJwtDecoder.withSecretKey(signingKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        // 기본값은 만료 뒤 60초까지 받아 준다.
        JwtTimestampValidator expiryValidator = new JwtTimestampValidator(Duration.ZERO);
        expiryValidator.setClock(clock);
        // 가입용 토큰도 같은 키로 서명하므로 종류(typ)를 확인한다.
        jwtDecoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(expiryValidator, JwtTypeValidator.jwt()));
    }

    public String issueAccessToken(Long accountId) {
        Instant issuedAt = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(accountId.toString())
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(ACCESS_TOKEN_LIFETIME))
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
    }

    public Optional<LoginAccount> findAccountByValidToken(String accessToken) {
        try {
            Jwt verifiedJwt = jwtDecoder.decode(accessToken);
            return Optional.of(new LoginAccount(Long.valueOf(verifiedJwt.getSubject()), AccountRole.MEMBER));
        } catch (JwtException exception) {
            // 예외를 던지면 틀린 토큰이 붙은 로그인 요청까지 막힌다.
            return Optional.empty();
        }
    }
}
