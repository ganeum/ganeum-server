package com.ganeum.account.security;

import com.ganeum.account.LoginAccount;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 설정에 적은 회원 번호만 관리자로 본다. account 칼럼에 두면 요청마다 DB를 읽어야 하고,
 * 계정을 고치는 코드의 실수로 관리자가 생길 수 있다. 관리자를 바꾸려면 다시 배포해야 한다.
 */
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
