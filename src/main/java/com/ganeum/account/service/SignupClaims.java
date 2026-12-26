package com.ganeum.account.service;

import com.ganeum.account.entity.SocialProvider;

/** 가입용 토큰에 담아 둔 소셜 계정. 소셜 서비스가 이메일을 주지 않으면 email은 null이다. */
record SignupClaims(SocialProvider provider, String providerSubject, String email) {}
