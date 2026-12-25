package com.ganeum.account.service;

import com.ganeum.account.entity.SocialProvider;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

@Service
public class SignupTokenService {

    static final String SIGNUP_TOKEN_PREFIX = "sut_";
    static final Duration SIGNUP_TOKEN_LIFETIME = Duration.ofMinutes(10);

    // access 토큰과 서명 키가 같다. 종류를 구분하지 않으면 소셜 회원번호가 가늠 계정 id로 읽혀 남의 계정으로 인증된다.
    private static final JwsHeader HEADER =
            JwsHeader.with(MacAlgorithm.HS256).type("signup+jwt").build();

    private final Clock clock;
    private final JwtEncoder jwtEncoder;

    public SignupTokenService(Clock clock, @Value("${ganeum.jwt-secret}") String jwtSecret) {
        this.clock = clock;
        this.jwtEncoder = NimbusJwtEncoder.withSecretKey(
                        new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"))
                .algorithm(MacAlgorithm.HS256)
                .build();
    }

    public String issueSignupToken(SocialProvider provider, String providerSubject, Optional<String> email) {
        Instant issuedAt = clock.instant();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .subject(providerSubject)
                .claim("provider", provider.name())
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(SIGNUP_TOKEN_LIFETIME));
        email.ifPresent(address -> claims.claim("email", address));
        return SIGNUP_TOKEN_PREFIX
                + jwtEncoder
                        .encode(JwtEncoderParameters.from(HEADER, claims.build()))
                        .getTokenValue();
    }
}
