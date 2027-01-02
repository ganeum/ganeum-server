package com.ganeum.account.service;

import com.ganeum.account.dto.CompareDefaults;
import com.ganeum.account.dto.MemberTokens;
import com.ganeum.account.dto.SignupRequest;
import com.ganeum.account.dto.SignupResponse;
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
    private final UserResponseAssembler userResponseAssembler;
    private final AccountRepository accountRepository;
    private final Clock clock;

    // 계정을 지운 직후 같은 소셜 계정으로 동시에 가입할 때 생기는 유일 키 교착을 재시도로 푼다.
    @Retryable(includes = PessimisticLockingFailureException.class, delay = 50, jitter = 25)
    // 없는 비회원 토큰으로 동시에 가입할 때 생기는 교착을 막는다.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SignupResponse signUp(SignupRequest request) {
        SignupClaims claims = signupTokenService
                .readValidToken(request.signupToken())
                .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED, "가입 시간이 지났어요. 다시 로그인해 주세요."));
        // 만료된 비회원 토큰 때문에 가입이 막히지 않게 새 계정을 만든다.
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
        return new SignupResponse(
                tokens.accessToken(), tokens.refreshToken(), userResponseAssembler.toResponse(member));
    }

    // 동시에 온 가입 요청은 위의 확인을 함께 통과할 수 있다.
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
