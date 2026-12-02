package com.ganeum.account;

/** 지금 요청한 계정. 컨트롤러는 {@code @AuthenticationPrincipal LoginAccount}로 받는다. */
public record LoginAccount(Long accountId, AccountRole role) {

    public boolean isMember() {
        return role == AccountRole.MEMBER;
    }
}
