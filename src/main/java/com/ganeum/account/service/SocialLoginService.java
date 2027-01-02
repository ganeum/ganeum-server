package com.ganeum.account.service;

import com.ganeum.account.dto.SocialLoginRequest;
import com.ganeum.account.dto.SocialLoginResponse;
import com.ganeum.account.entity.Account;
import com.ganeum.account.entity.SocialProvider;
import com.ganeum.account.repository.command.AccountRepository;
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
    private final UserResponseAssembler userResponseAssembler;
    private final SignupTokenService signupTokenService;

    SocialLoginService(
            List<SocialClient> socialClients,
            AccountRepository accountRepository,
            MemberTokenService memberTokenService,
            UserResponseAssembler userResponseAssembler,
            SignupTokenService signupTokenService) {
        this.socialClients =
                socialClients.stream().collect(Collectors.toMap(SocialClient::provider, Function.identity()));
        this.accountRepository = accountRepository;
        this.memberTokenService = memberTokenService;
        this.userResponseAssembler = userResponseAssembler;
        this.signupTokenService = signupTokenService;
    }

    // 소셜 제공자의 응답을 기다리는 동안 DB 커넥션을 쥐지 않도록 트랜잭션으로 묶지 않는다.
    public SocialLoginResponse login(SocialLoginRequest request) {
        SocialClient socialClient = socialClients.get(request.provider());
        String providerSubject = socialClient.getProviderSubject(request.token());
        return accountRepository
                .findByProviderAndProviderSubject(request.provider(), providerSubject)
                .map(this::signIn)
                .orElseGet(() -> requireSignup(socialClient, providerSubject, request.token()));
    }

    private SocialLoginResponse signIn(Account account) {
        return SocialLoginResponse.signedIn(
                memberTokenService.issueTokens(account.getId()), userResponseAssembler.toResponse(account));
    }

    private SocialLoginResponse requireSignup(SocialClient socialClient, String providerSubject, String socialToken) {
        Optional<String> email = socialClient.findVerifiedEmail(socialToken);
        String signupToken = signupTokenService.issueSignupToken(socialClient.provider(), providerSubject, email);
        return SocialLoginResponse.signupRequired(signupToken, email.orElse(null));
    }
}
