package com.ganeum.account.service;

import com.ganeum.account.dto.SocialLoginRequest;
import com.ganeum.account.dto.SocialLoginResponse;
import com.ganeum.account.dto.UserResponse;
import com.ganeum.account.entity.Account;
import com.ganeum.account.entity.SocialProvider;
import com.ganeum.account.repository.command.AccountRepository;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SocialLoginService {

    private final KakaoClient kakaoClient;
    private final AccountRepository accountRepository;
    private final MemberTokenService memberTokenService;
    private final SignupTokenService signupTokenService;
    private final GuestMergeService guestMergeService;

    // @Transactional을 붙이지 않는다. 붙이면 소셜 로그인 제공자의 응답을 기다리는 동안 DB 커넥션을 놓지 않아서,
    // 제공자가 느려질 때 로그인과 상관없는 API까지 커넥션을 기다리게 된다.
    public SocialLoginResponse login(SocialLoginRequest request) {
        if (request.provider() != SocialProvider.KAKAO) {
            throw new ApiException(ErrorCode.VALIDATION, "아직 지원하지 않는 로그인 방법이에요.");
        }
        String memberNumber = kakaoClient.getMemberNumber(request.token());
        return accountRepository
                .findByProviderAndProviderSubject(SocialProvider.KAKAO, memberNumber)
                .map(member -> signIn(member, request.guestToken()))
                .orElseGet(() -> requireSignup(memberNumber, request.token()));
    }

    private SocialLoginResponse signIn(Account member, String guestToken) {
        guestMergeService.mergeIntoMember(guestToken, member.getId());
        return SocialLoginResponse.signedIn(memberTokenService.issueTokens(member.getId()), UserResponse.from(member));
    }

    private SocialLoginResponse requireSignup(String memberNumber, String kakaoToken) {
        Optional<String> email = kakaoClient.findVerifiedEmail(kakaoToken);
        String signupToken = signupTokenService.issueSignupToken(SocialProvider.KAKAO, memberNumber, email);
        return SocialLoginResponse.signupRequired(signupToken, email.orElse(null));
    }
}
