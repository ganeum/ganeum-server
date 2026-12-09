package com.ganeum.account;

public record LoginAccount(Long accountId, AccountRole role) {

    public boolean isMember() {
        return role == AccountRole.MEMBER;
    }
}
