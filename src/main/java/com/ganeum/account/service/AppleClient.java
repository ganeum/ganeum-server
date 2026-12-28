package com.ganeum.account.service;

import com.ganeum.account.entity.SocialProvider;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 앱이 Apple 로그인에서 받은 ID 토큰을 확인한다. */
@Component
public class AppleClient implements SocialClient {

    private static final Set<String> ISSUERS = Set.of("https://appleid.apple.com");

    private final IdTokenVerifier idTokenVerifier;

    public AppleClient(
            @Value("${ganeum.apple.jwk-set-uri}") String jwkSetUri,
            @Value("${ganeum.apple.client-ids}") Set<String> clientIds,
            @Value("${ganeum.apple.timeout}") Duration timeout) {
        this.idTokenVerifier = new IdTokenVerifier(jwkSetUri, ISSUERS, clientIds, timeout);
    }

    @Override
    public SocialProvider provider() {
        return SocialProvider.APPLE;
    }

    @Override
    public String getProviderSubject(String idToken) {
        return idTokenVerifier.verify(idToken).getSubject();
    }

    @Override
    public Optional<String> findVerifiedEmail(String idToken) {
        return idTokenVerifier.findVerifiedEmail(idToken);
    }
}
