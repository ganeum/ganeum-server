package com.ganeum.account.service;

import com.ganeum.account.entity.SocialProvider;
import java.util.Optional;

/** 앱이 소셜 SDK에서 받은 토큰을 확인한다. 소셜 로그인 제공자마다 하나씩 구현한다. */
interface SocialClient {

    SocialProvider provider();

    /** 토큰 주인의 고유 id. 틀린 토큰이면 SOCIAL_TOKEN_INVALID, 제공자에 장애가 나면 SOCIAL_UNAVAILABLE이다. */
    String getProviderSubject(String token);

    Optional<String> findVerifiedEmail(String token);
}
