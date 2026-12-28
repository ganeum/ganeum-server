package com.ganeum.account.security;

import com.ganeum.account.LoginAccount;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class AdminAccounts {

    private final Set<Long> accountIds;

    AdminAccounts(@Value("${ganeum.admin.account-ids}") Set<Long> accountIds) {
        this.accountIds = accountIds;
    }

    boolean contains(LoginAccount account) {
        return account.isMember() && accountIds.contains(account.accountId());
    }
}
