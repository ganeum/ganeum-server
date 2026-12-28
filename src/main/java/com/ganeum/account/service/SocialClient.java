package com.ganeum.account.service;

import com.ganeum.account.entity.SocialProvider;
import java.util.Optional;

interface SocialClient {

    SocialProvider provider();

    /** 틀린 토큰이면 SOCIAL_TOKEN_INVALID, 제공자 장애면 SOCIAL_UNAVAILABLE을 던진다. */
    String getProviderSubject(String token);

    Optional<String> findVerifiedEmail(String token);
}
