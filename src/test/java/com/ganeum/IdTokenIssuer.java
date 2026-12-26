package com.ganeum;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.function.Consumer;

/** Google과 Apple 대신 ID 토큰을 발급한다. 만료 시각을 따로 정하지 않으면 1시간 뒤에 만료된다. */
public final class IdTokenIssuer {

    private final RSAKey signingKey;

    public IdTokenIssuer() {
        this("test-key");
    }

    public IdTokenIssuer(String keyId) {
        try {
            signingKey = new RSAKeyGenerator(2048).keyID(keyId).generate();
        } catch (JOSEException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public String jwkSetJson() {
        return new JWKSet(signingKey.toPublicJWK()).toString();
    }

    public String issue(Consumer<JWTClaimsSet.Builder> claimsCustomizer) {
        Instant now = Instant.now();
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plus(Duration.ofHours(1))));
        claimsCustomizer.accept(claims);
        try {
            SignedJWT idToken = new SignedJWT(
                    new JWSHeader.Builder(JWSAlgorithm.RS256)
                            .keyID(signingKey.getKeyID())
                            .build(),
                    claims.build());
            idToken.sign(new RSASSASigner(signingKey));
            return idToken.serialize();
        } catch (JOSEException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
