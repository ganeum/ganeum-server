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
        Plan plan,
        Limits limits) {

    public record Limits(int ganeumiTurnsPerDay, int ganeumiTurnsLeft) {

        public static Limits of(Plan plan, int turnsUsedToday) {
            int turnsPerDay = plan.getGaneumiTurnsPerDay();
            return new Limits(turnsPerDay, Math.max(turnsPerDay - turnsUsedToday, 0));
        }
    }

    public record Defaults(String region, String channel, String period) {}

    public static UserResponse of(Account account, int turnsUsedToday) {
        return new UserResponse(
                account.getId(),
                account.getNickname(),
                account.getProvider(),
                account.getEmail(),
                new Defaults(account.getDefaultRegion(), account.getDefaultChannel(), account.getDefaultPeriod()),
                account.getJoinedAt(),
                account.getPlan(),
                Limits.of(account.getPlan(), turnsUsedToday));
    }
}
