package com.ganeum.account.service;

import com.ganeum.account.dto.SocialLoginRequest;
import com.ganeum.account.dto.SocialLoginResponse;
import com.ganeum.account.dto.UserResponse;
import com.ganeum.account.entity.Account;
import com.ganeum.account.entity.SocialProvider;
import com.ganeum.account.repository.command.AccountRepository;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class SocialLoginService {

    private final Map<SocialProvider, SocialClient> socialClients;
    private final AccountRepository accountRepository;
    private final MemberTokenService memberTokenService;
    private final SignupTokenService signupTokenService;

    SocialLoginService(
            List<SocialClient> socialClients,
            AccountRepository accountRepository,
            MemberTokenService memberTokenService,
            SignupTokenService signupTokenService) {
        this.socialClients =
                socialClients.stream().collect(Collectors.toMap(SocialClient::provider, Function.identity()));
        this.accountRepository = accountRepository;
        this.memberTokenService = memberTokenService;
        this.signupTokenService = signupTokenService;
    }

    // @Transactional을 붙이지 않는다. 붙이면 소셜 로그인 제공자의 응답을 기다리는 동안 DB 커넥션을 놓지 않아서,
    // 제공자가 느려질 때 로그인과 상관없는 API까지 커넥션을 기다리게 된다.
    public SocialLoginResponse login(SocialLoginRequest request) {
        SocialClient socialClient = socialClients.get(request.provider());
        if (socialClient == null) {
            throw new ApiException(ErrorCode.VALIDATION, "아직 지원하지 않는 로그인 방법이에요.");
        }
        String providerSubject = socialClient.getProviderSubject(request.token());
        return accountRepository
                .findByProviderAndProviderSubject(request.provider(), providerSubject)
                .map(this::signIn)
                .orElseGet(() -> requireSignup(socialClient, providerSubject, request.token()));
    }

    private SocialLoginResponse signIn(Account account) {
        return SocialLoginResponse.signedIn(
                memberTokenService.issueTokens(account.getId()), UserResponse.from(account));
    }

    private SocialLoginResponse requireSignup(SocialClient socialClient, String providerSubject, String socialToken) {
        Optional<String> email = socialClient.findVerifiedEmail(socialToken);
        String signupToken = signupTokenService.issueSignupToken(socialClient.provider(), providerSubject, email);
        return SocialLoginResponse.signupRequired(signupToken, email.orElse(null));
    }
}
