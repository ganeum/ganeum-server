package com.ganeum.account.repository.query;

import static com.ganeum.global.jooq.Tables.ACCOUNT;

import com.ganeum.account.dto.UserResponse;
import com.ganeum.account.entity.AccountKind;
import com.ganeum.account.entity.Plan;
import com.ganeum.account.entity.SocialProvider;
import java.time.ZoneOffset;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Records;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class UserQueryRepository {

    private final DSLContext dslContext;

    public Optional<UserResponse> findMember(long accountId) {
        return dslContext
                .select(
                        ACCOUNT.ID,
                        ACCOUNT.NICKNAME,
                        ACCOUNT.PROVIDER.convertFrom(SocialProvider::valueOf),
                        ACCOUNT.EMAIL,
                        DSL.row(ACCOUNT.DEFAULT_REGION, ACCOUNT.DEFAULT_CHANNEL, ACCOUNT.DEFAULT_PERIOD)
                                .mapping(UserResponse.Defaults::new),
                        ACCOUNT.JOINED_AT.convertFrom(joinedAt -> joinedAt.toInstant(ZoneOffset.UTC)),
                        ACCOUNT.PLAN.convertFrom(Plan::valueOf))
                .from(ACCOUNT)
                .where(ACCOUNT.ID.eq(accountId), ACCOUNT.KIND.eq(AccountKind.MEMBER.name()))
                .fetchOptional(Records.mapping(UserResponse::new));
    }
}
