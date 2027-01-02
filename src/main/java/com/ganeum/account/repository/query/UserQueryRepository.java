package com.ganeum.account.repository.query;

import static com.ganeum.global.jooq.Tables.ACCOUNT;
import static com.ganeum.global.jooq.Tables.DAILY_USAGE;

import com.ganeum.account.UsageKind;
import com.ganeum.account.dto.UserResponse;
import com.ganeum.account.entity.AccountKind;
import com.ganeum.account.entity.Plan;
import com.ganeum.account.entity.SocialProvider;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Records;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class UserQueryRepository {

    private final DSLContext dslContext;

    public Optional<UserResponse> findMember(long accountId, LocalDate today) {
        return dslContext
                .select(
                        ACCOUNT.ID,
                        ACCOUNT.NICKNAME,
                        ACCOUNT.PROVIDER.convertFrom(SocialProvider::valueOf),
                        ACCOUNT.EMAIL,
                        DSL.row(ACCOUNT.DEFAULT_REGION, ACCOUNT.DEFAULT_CHANNEL, ACCOUNT.DEFAULT_PERIOD)
                                .mapping(UserResponse.Defaults::new),
                        ACCOUNT.JOINED_AT.convertFrom(joinedAt -> joinedAt.toInstant(ZoneOffset.UTC)),
                        ACCOUNT.PLAN.convertFrom(Plan::valueOf),
                        DSL.row(ACCOUNT.PLAN, turnsUsedOn(accountId, today))
                                .mapping((plan, turnsUsedToday) ->
                                        UserResponse.Limits.of(Plan.valueOf(plan), turnsUsedToday)))
                .from(ACCOUNT)
                .where(ACCOUNT.ID.eq(accountId), ACCOUNT.KIND.eq(AccountKind.MEMBER.name()))
                .fetchOptional(Records.mapping(UserResponse::new));
    }

    public int countTurns(long accountId, LocalDate today) {
        return dslContext.select(turnsUsedOn(accountId, today)).fetchSingle().value1();
    }

    private static Field<Integer> turnsUsedOn(long accountId, LocalDate usageDate) {
        return DSL.coalesce(
                DSL.field(DSL.select(DAILY_USAGE.USED)
                        .from(DAILY_USAGE)
                        .where(DAILY_USAGE.ACCOUNT_ID.eq(accountId), DAILY_USAGE.USAGE_DATE.eq(usageDate))
                        .and(DAILY_USAGE.KIND.eq(UsageKind.GANEUMI_TURN.name()))),
                0);
    }
}
