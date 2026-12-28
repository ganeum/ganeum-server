package com.ganeum.account.service;

import com.ganeum.account.entity.SocialProvider;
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
import org.springframework.security.oauth2.jwt.JwsHeader;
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
public class SignupTokenService {

    static final String SIGNUP_TOKEN_PREFIX = "sut_";
    static final Duration SIGNUP_TOKEN_LIFETIME = Duration.ofMinutes(10);

    private static final String TOKEN_TYPE = "signup+jwt";

    // access 토큰과 서명 키가 같다. 종류를 구분하지 않으면 소셜 회원번호가 가늠 계정 id로 읽혀 남의 계정으로 인증된다.
    private static final JwsHeader HEADER =
            JwsHeader.with(MacAlgorithm.HS256).type(TOKEN_TYPE).build();

    private final Clock clock;
    private final JwtEncoder jwtEncoder;
    private final NimbusJwtDecoder jwtDecoder;

    public SignupTokenService(Clock clock, @Value("${ganeum.jwt-secret}") String jwtSecret) {
        SecretKey signingKey = new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.clock = clock;
        this.jwtEncoder = NimbusJwtEncoder.withSecretKey(signingKey)
                .algorithm(MacAlgorithm.HS256)
                .build();
        this.jwtDecoder = NimbusJwtDecoder.withSecretKey(signingKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .validateType(false)
                .build();
        JwtTimestampValidator expiryValidator = new JwtTimestampValidator(Duration.ZERO);
        expiryValidator.setClock(clock);
        // 회원의 access 토큰도 서명 키가 같아서, 종류를 확인하지 않으면 여기서 걸러지지 않는다.
        // 그러면 access 토큰에 없는 provider를 읽다가 401이 아니라 500으로 답한다.
        jwtDecoder.setJwtValidator(
                new DelegatingOAuth2TokenValidator<>(expiryValidator, new JwtTypeValidator(TOKEN_TYPE)));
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

    Optional<SignupClaims> readValidToken(String signupToken) {
        if (!signupToken.startsWith(SIGNUP_TOKEN_PREFIX)) {
            return Optional.empty();
        }
        try {
            Jwt verifiedJwt = jwtDecoder.decode(signupToken.substring(SIGNUP_TOKEN_PREFIX.length()));
            return Optional.of(new SignupClaims(
                    SocialProvider.valueOf(verifiedJwt.getClaimAsString("provider")),
                    verifiedJwt.getSubject(),
                    verifiedJwt.getClaimAsString("email")));
        } catch (JwtException exception) {
            return Optional.empty();
        }
    }
}
