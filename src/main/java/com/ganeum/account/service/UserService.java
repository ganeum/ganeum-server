package com.ganeum.account.service;

import com.ganeum.account.dto.CompareDefaults;
import com.ganeum.account.dto.UserResponse;
import com.ganeum.account.dto.UserUpdateRequest;
import com.ganeum.account.entity.Account;
import com.ganeum.account.repository.command.AccountRepository;
import com.ganeum.account.repository.query.UserQueryRepository;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserQueryRepository userQueryRepository;
    private final AccountRepository accountRepository;

    @Transactional(readOnly = true)
    public UserResponse getUser(long accountId) {
        return userQueryRepository.findMember(accountId).orElseThrow(UserService::accountGone);
    }

    @Transactional
    public UserResponse updateUser(long accountId, UserUpdateRequest request) {
        Account member = accountRepository.findById(accountId).orElseThrow(UserService::accountGone);
        if (request.nickname() != null) {
            member.changeNickname(request.nickname());
        }
        CompareDefaults defaults = request.defaults();
        if (defaults != null) {
            member.changeDefaults(defaults.region(), defaults.channel(), defaults.period());
        }
        return UserResponse.from(member);
    }

    // access 토큰은 계정이 지워진 뒤에도 만료될 때까지 인증을 통과한다. 404로 답하면 앱이 다시 로그인시키지 않는다.
    private static ApiException accountGone() {
        return new ApiException(ErrorCode.UNAUTHENTICATED);
    }
}
