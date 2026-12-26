package com.ganeum.account;

import static com.ganeum.global.jooq.Tables.ACCOUNT;

import java.time.LocalDateTime;
import org.jooq.DSLContext;

public final class MemberFixture {

    private MemberFixture() {}

    // 만든 시각과 가입한 시각을 다르게 둔다. 비회원으로 먼저 쓰다가 가입한 회원이 그렇다.
    public static void save(DSLContext dslContext, long memberId) {
        dslContext
                .insertInto(ACCOUNT)
                .set(ACCOUNT.ID, memberId)
                .set(ACCOUNT.KIND, "MEMBER")
                .set(ACCOUNT.PROVIDER, "KAKAO")
                .set(ACCOUNT.PROVIDER_SUBJECT, "kakao-" + memberId)
                .set(ACCOUNT.NICKNAME, "장보는곰")
                .set(ACCOUNT.EMAIL, "bear@kakao.com")
                .set(ACCOUNT.CREATED_AT, LocalDateTime.of(2026, 11, 1, 0, 0))
                .set(ACCOUNT.JOINED_AT, LocalDateTime.of(2026, 11, 24, 1, 20))
                .set(ACCOUNT.UPDATED_AT, LocalDateTime.of(2026, 11, 24, 1, 20))
                .execute();
    }
}
