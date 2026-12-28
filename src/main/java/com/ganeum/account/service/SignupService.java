package com.ganeum.account.service;

import com.ganeum.account.dto.CompareDefaults;
import com.ganeum.account.dto.MemberTokens;
import com.ganeum.account.dto.SignupRequest;
import com.ganeum.account.dto.SignupResponse;
import com.ganeum.account.dto.UserResponse;
import com.ganeum.account.entity.Account;
import com.ganeum.account.repository.command.AccountRepository;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SignupService {

    private final SignupTokenService signupTokenService;
    private final GuestTokenService guestTokenService;
    private final MemberTokenService memberTokenService;
    private final AccountRepository accountRepository;
    private final Clock clock;

    // 기본 격리 수준에서는 없는 비회원 토큰을 잠그며 찾을 때 그 주변에 새 행을 넣는 것까지 막는다.
    // 그러면 이미 없어진 비회원 토큰으로 동시에 가입하는 사람들이 서로를 기다리다 교착으로 실패한다.
    // 그래도 계정을 지운 직후 같은 소셜 계정의 가입이 동시에 오면 유일 키에서 교착이 날 수 있어, 처음부터 다시 실행한다.
    @Retryable(includes = PessimisticLockingFailureException.class, delay = 50, jitter = 25)
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SignupResponse signUp(SignupRequest request) {
        SignupClaims claims = signupTokenService
                .readValidToken(request.signupToken())
                .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED, "가입 시간이 지났어요. 다시 로그인해 주세요."));
        // 만료된 비회원 토큰으로도 가입은 되어야 하므로, 쓸 수 없는 토큰은 오류로 답하지 않고 새 계정을 만든다.
        Optional<Account> guest = guestTokenService.findValidGuestForUpdate(request.guestToken());
        if (accountRepository.existsByProviderAndProviderSubject(claims.provider(), claims.providerSubject())) {
            throw alreadyJoined();
        }
        Account account = guest.orElseGet(Account::createEmpty);
        account.joinAsMember(
                claims.provider(), claims.providerSubject(), claims.email(), request.nickname(), joinedAt());
        CompareDefaults defaults = request.defaults();
        if (defaults != null) {
            account.changeDefaults(defaults.region(), defaults.channel(), defaults.period());
        }
        Account member = saveMember(account);
        MemberTokens tokens = memberTokenService.issueTokens(member.getId());
        return new SignupResponse(tokens.accessToken(), tokens.refreshToken(), UserResponse.from(member));
    }

    // 같은 소셜 계정의 가입 요청이 동시에 오면 둘 다 위의 확인을 통과하므로, 유일 키 위반도 409로 바꾼다.
    private Account saveMember(Account account) {
        try {
            return accountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException exception) {
            throw alreadyJoined();
        }
    }

    private static ApiException alreadyJoined() {
        return new ApiException(ErrorCode.CONFLICT, "이미 가입한 계정이에요. 다시 로그인해 주세요.");
    }

    // DATETIME(3)이 밀리초 아래를 반올림해서, 미리 잘라야 응답 값과 저장된 값이 같다.
    private Instant joinedAt() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }
}
