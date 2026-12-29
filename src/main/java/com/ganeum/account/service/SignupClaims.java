package com.ganeum.account.service;

import com.ganeum.account.entity.SocialProvider;

record SignupClaims(SocialProvider provider, String providerSubject, String email) {}
