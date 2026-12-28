package com.ganeum.account.dto;

public record SignupResponse(String accessToken, String refreshToken, UserResponse user) {}
