package com.ganeum.account.service;

import com.ganeum.account.dto.CompareDefaults;
import com.ganeum.account.dto.UserResponse;
import com.ganeum.account.dto.UserUpdateRequest;
import com.ganeum.account.entity.Account;
import com.ganeum.account.repository.command.AccountRepository;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserResponseAssembler userResponseAssembler;
    private final AccountRepository accountRepository;

    @Transactional(readOnly = true)
    public UserResponse getUser(long accountId) {
        return userResponseAssembler.find(accountId).orElseThrow(UserService::accountGone);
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
        return userResponseAssembler.toResponse(member);
    }

    // 404로 답하면 앱이 다시 로그인시키지 않는다.
    private static ApiException accountGone() {
        return new ApiException(ErrorCode.UNAUTHENTICATED);
    }
}
