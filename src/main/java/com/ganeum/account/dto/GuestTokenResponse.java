package com.ganeum.account.dto;

import java.time.Instant;

public record GuestTokenResponse(String guestToken, Instant expiresAt) {}
