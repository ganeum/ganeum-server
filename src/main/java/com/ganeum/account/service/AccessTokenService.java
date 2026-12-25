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
        // 기본 설정은 서버마다 시계가 조금씩 다를 때를 대비해 만료된 토큰도 60초 동안 더 받아 준다.
        // 여기서는 발급한 서버가 직접 확인하므로 0초로 바꿔, 만료되면 바로 거절한다.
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
                .expiresAt(issuedAt.plus(ACCESS_TOKEN_LIFETIME))
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
    }

    public Optional<LoginAccount> findAccountByValidToken(String accessToken) {
        try {
            Jwt verifiedJwt = jwtDecoder.decode(accessToken);
            return Optional.of(new LoginAccount(Long.valueOf(verifiedJwt.getSubject()), AccountRole.MEMBER));
        } catch (JwtException exception) {
            // 만료됐거나 위조된 토큰은 토큰이 없는 것과 똑같이 다룬다. 예외를 그대로 던지면
            // 로그인처럼 토큰이 필요 없는 요청도, 틀린 토큰이 붙어 있다는 이유로 401이 된다.
            return Optional.empty();
        }
    }
}
