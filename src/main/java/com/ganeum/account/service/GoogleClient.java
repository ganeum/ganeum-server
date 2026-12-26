package com.ganeum.account.service;

import com.ganeum.account.entity.SocialProvider;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 앱이 Google SDK에서 받은 ID 토큰을 확인한다. */
@Component
public class GoogleClient implements SocialClient {

    // Google은 두 가지 형식 가운데 하나로 보낸다고 안내한다.
    private static final Set<String> ISSUERS = Set.of("https://accounts.google.com", "accounts.google.com");

    private final IdTokenVerifier idTokenVerifier;

    public GoogleClient(
            @Value("${ganeum.google.jwk-set-uri}") String jwkSetUri,
            @Value("${ganeum.google.client-ids}") Set<String> clientIds,
            @Value("${ganeum.google.timeout}") Duration timeout) {
        this.idTokenVerifier = new IdTokenVerifier(jwkSetUri, ISSUERS, clientIds, timeout);
    }

    @Override
    public SocialProvider provider() {
        return SocialProvider.GOOGLE;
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
