package com.ganeum.account.dto;

import com.ganeum.account.entity.Account;
import com.ganeum.account.entity.Plan;
import com.ganeum.account.entity.SocialProvider;
import java.time.Instant;

public record UserResponse(
        Long id,
        String nickname,
        SocialProvider provider,
        String email,
        Defaults defaults,
        Instant createdAt,
        Plan plan) {

    public record Defaults(String region, String channel, String period) {}

    public static UserResponse from(Account account) {
        return new UserResponse(
                account.getId(),
                account.getNickname(),
                account.getProvider(),
                account.getEmail(),
                new Defaults(account.getDefaultRegion(), account.getDefaultChannel(), account.getDefaultPeriod()),
                account.getJoinedAt(),
                account.getPlan());
    }
}
