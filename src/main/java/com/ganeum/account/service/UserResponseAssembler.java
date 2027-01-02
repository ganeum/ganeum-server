package com.ganeum.account.service;

import com.ganeum.account.dto.UserResponse;
import com.ganeum.account.entity.Account;
import com.ganeum.account.repository.query.UserQueryRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class UserResponseAssembler {

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final UserQueryRepository userQueryRepository;
    private final Clock clock;

    Optional<UserResponse> find(long accountId) {
        return userQueryRepository.findMember(accountId, today());
    }

    UserResponse toResponse(Account member) {
        return UserResponse.of(member, userQueryRepository.countTurns(member.getId(), today()));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(KOREA));
    }
}
