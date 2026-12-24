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

    static final Duration TOKEN_LIFETIME = Duration.ofHours(1);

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
        // 발급과 확인을 같은 서버가 해서, 기본값인 60초 오차 허용이 필요 없다.
        JwtTimestampValidator expiryValidator = new JwtTimestampValidator(Duration.ZERO);
        expiryValidator.setClock(clock);
        // 기본 검증기를 바꾸면 종류(typ) 확인도 빠진다. 가입용 토큰도 같은 키로 서명하므로 여기서 걸러야 한다.
        jwtDecoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(expiryValidator, JwtTypeValidator.jwt()));
    }

    public String issueAccessToken(Long accountId) {
        Instant issuedAt = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(accountId.toString())
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(TOKEN_LIFETIME))
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
    }

    public Optional<LoginAccount> findAccountByValidToken(String token) {
        try {
            Jwt accessToken = jwtDecoder.decode(token);
            return Optional.of(new LoginAccount(Long.valueOf(accessToken.getSubject()), AccountRole.MEMBER));
        } catch (JwtException exception) {
            return Optional.empty();
        }
    }
}
