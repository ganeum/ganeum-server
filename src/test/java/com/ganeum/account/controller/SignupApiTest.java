package com.ganeum.account.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.SocialApiStub;
import com.ganeum.account.entity.Account;
import com.ganeum.account.entity.AccountKind;
import com.ganeum.account.entity.SocialProvider;
import com.ganeum.account.repository.command.AccountRepository;
import com.ganeum.account.repository.command.RefreshTokenRepository;
import com.ganeum.account.service.AccessTokenService;
import com.ganeum.account.service.GuestTokenService;
import com.ganeum.account.service.SignupTokenService;
import com.jayway.jsonpath.JsonPath;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;

class SignupApiTest extends IntegrationTestSupport {

    static final String MEMBER_NUMBER = "4123456789";
    static final String CATALOG_SEARCH = "/api/v1/search?q=ramen";

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    RefreshTokenRepository refreshTokenRepository;

    @Autowired
    SignupTokenService signupTokenService;

    @Autowired
    AccessTokenService accessTokenService;

    @Test
    @DisplayName("비회원 토큰 없이 가입하면 새 회원 계정을 만들고 가늠 토큰과 회원 정보를 돌려준다")
    void createsMemberAccount() throws Exception {
        // given
        String signupToken = issueSignupToken(MEMBER_NUMBER);

        // when
        ResultActions response = signUp(signupRequest(signupToken));

        // then
        response.andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/users/me"))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.data.user.nickname").value("장보는곰"))
                .andExpect(jsonPath("$.data.user.provider").value("KAKAO"))
                .andExpect(jsonPath("$.data.user.email").value("bear@kakao.com"))
                .andExpect(jsonPath("$.data.user.defaults.region").value("NATIONAL"))
                .andExpect(jsonPath("$.data.user.defaults.channel").value("OFFLINE"))
                .andExpect(jsonPath("$.data.user.defaults.period").value("3M"))
                .andExpect(jsonPath("$.data.user.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.data.user.plan").value("FREE"));

        Account member = accountRepository.findAll().getFirst();
        assertThat(member.getKind()).isEqualTo(AccountKind.MEMBER);
        assertThat(member.getProviderSubject()).isEqualTo(MEMBER_NUMBER);
        assertThat(member.getJoinedAt()).isNotNull();
        assertThat(member.getTermsAgreedAt()).isEqualTo(member.getJoinedAt());
        assertThat(member.getPrivacyAgreedAt()).isEqualTo(member.getJoinedAt());
        assertThat(refreshTokenRepository.findAll())
                .singleElement()
                .satisfies(
                        refreshToken -> assertThat(refreshToken.getAccountId()).isEqualTo(member.getId()));
    }

    @Test
    @DisplayName("비회원 토큰을 넣어 가입하면 같은 계정이 회원이 되고, 비회원 토큰은 더 쓸 수 없다")
    void guestAccountBecomesMember() throws Exception {
        // given
        String guestToken = issueGuestToken();
        Account guest = accountRepository.findAll().getFirst();

        // when: 비회원 토큰을 넣어 가입한다
        ResultActions signupResponse = signUp(signupRequest(issueSignupToken(MEMBER_NUMBER), guestToken));

        // then
        signupResponse
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.user.id").value(guest.getId()));
        assertThat(accountRepository.findAll())
                .singleElement()
                .extracting(Account::getKind)
                .isEqualTo(AccountKind.MEMBER);

        // when: 가입한 뒤에 회원 토큰과 비회원 토큰으로 요청한다
        String accessToken = read(signupResponse, "$.data.accessToken");
        ResultActions memberResponse = searchCatalog(accessToken);
        ResultActions guestResponse = searchCatalog(guestToken);

        // then
        memberResponse.andExpect(status().isOk());
        guestResponse.andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {"gst_nobody", ""})
    @DisplayName("쓸 수 없는 비회원 토큰을 보내도 새 계정으로 가입한다")
    void unknownGuestTokenDoesNotBlockSignup(String guestToken) throws Exception {
        // when
        ResultActions response = signUp(signupRequest(issueSignupToken(MEMBER_NUMBER), guestToken));

        // then
        response.andExpect(status().isCreated());
        assertThat(accountRepository.count()).isOne();
    }

    @Test
    @DisplayName("90일이 지난 비회원 토큰을 보내면 새 계정으로 가입하고, 비회원 계정은 그대로 남는다")
    void expiredGuestTokenDoesNotBlockSignup() throws Exception {
        // given
        Clock ninetyOneDaysAgo = Clock.fixed(Instant.now().minus(Duration.ofDays(91)), ZoneOffset.UTC);
        String expiredGuestToken = new GuestTokenService(accountRepository, ninetyOneDaysAgo)
                .issueGuestToken(UUID.randomUUID())
                .guestToken();
        Long guestId = accountRepository.findAll().getFirst().getId();

        // when
        ResultActions response = signUp(signupRequest(issueSignupToken(MEMBER_NUMBER), expiredGuestToken));

        // then
        response.andExpect(status().isCreated());
        assertThat(accountRepository.count()).isEqualTo(2);
        assertThat(accountRepository.findById(guestId).orElseThrow().getKind()).isEqualTo(AccountKind.GUEST);
    }

    @Test
    @DisplayName("비교 기본값은 보낸 칸만 바뀌고 나머지는 전국, 오프라인, 3개월이다")
    void savesOnlySentDefaults() throws Exception {
        // when
        ResultActions response = signUp("""
                {"signupToken": "%s", "nickname": "장보는곰", "defaults": {"region": "12"},
                 "agreements": {"terms": true, "privacy": true}}
                """.formatted(issueSignupToken(MEMBER_NUMBER)));

        // then
        response.andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.user.defaults.region").value("12"))
                .andExpect(jsonPath("$.data.user.defaults.channel").value("OFFLINE"))
                .andExpect(jsonPath("$.data.user.defaults.period").value("3M"));
    }

    @Test
    @DisplayName("가입한 뒤 같은 소셜 계정으로 로그인하면 SIGNED_IN이다")
    void joinedMemberCanSignIn() throws Exception {
        // given
        signUp(signupRequest(issueSignupToken(MEMBER_NUMBER))).andExpect(status().isCreated());
        SOCIAL_API.respond(SocialApiStub.KAKAO_TOKEN_INFO, 200, """
                {"id": %s, "expires_in": 7199, "app_id": %d}
                """.formatted(MEMBER_NUMBER, KAKAO_APP_ID));

        // when
        ResultActions response = mockMvc.perform(post("/api/v1/auth/social")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"provider": "KAKAO", "token": "kakao-token"}
                        """));

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SIGNED_IN"))
                .andExpect(jsonPath("$.data.user.nickname").value("장보는곰"));
    }

    @Test
    @DisplayName("이미 가입한 소셜 계정이면 409이고, 비회원 계정은 그대로 남는다")
    void alreadyJoinedAccountIsConflict() throws Exception {
        // given
        String signupToken = issueSignupToken(MEMBER_NUMBER);
        signUp(signupRequest(signupToken)).andExpect(status().isCreated());
        String guestToken = issueGuestToken();

        // when
        ResultActions response = signUp(signupRequest(signupToken, guestToken));

        // then
        response.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ERR_CONFLICT"));
        searchCatalog(guestToken).andExpect(status().isOk());
    }

    @Test
    @DisplayName("같은 가입 요청이 동시에 와도 한 번만 가입되고 나머지는 409다")
    void simultaneousSignupsCreateOneMember() throws Exception {
        // given
        String requestBody = signupRequest(issueSignupToken(MEMBER_NUMBER));

        // when
        List<MockHttpServletResponse> responses = sendAtTheSameTime(5, () -> signUp(requestBody));

        // then
        assertThat(responses)
                .extracting(MockHttpServletResponse::getStatus)
                .containsExactlyInAnyOrder(201, 409, 409, 409, 409);
        assertThat(accountRepository.count()).isOne();
        assertThat(refreshTokenRepository.count()).isOne();
    }

    @Test
    @DisplayName("한 비회원 토큰으로 두 소셜 계정이 동시에 가입해도 비회원 계정은 한 회원에게만 간다")
    void guestAccountGoesToOnlyOneMember() throws Exception {
        // given
        String guestToken = issueGuestToken();
        String firstRequest = signupRequest(issueSignupToken("1"), guestToken);
        String secondRequest = signupRequest(issueSignupToken("2"), guestToken);

        // when
        List<MockHttpServletResponse> responses =
                sendAtTheSameTime(List.of(() -> signUp(firstRequest), () -> signUp(secondRequest)));

        // then
        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactly(201, 201);
        assertThat(accountRepository.findAll())
                .extracting(Account::getProviderSubject)
                .containsExactlyInAnyOrder("1", "2");
    }

    @Test
    @DisplayName("이미 없어진 비회원 토큰을 가진 사람들이 동시에 가입해도 모두 가입된다")
    void simultaneousSignupsWithUnknownGuestTokensAllSucceed() throws Exception {
        // given
        List<Callable<ResultActions>> requests = IntStream.range(0, 8)
                .mapToObj(number -> signupRequest(issueSignupToken("member-" + number), "gst_gone-" + number))
                .<Callable<ResultActions>>map(requestBody -> () -> signUp(requestBody))
                .toList();

        // when
        List<MockHttpServletResponse> responses = sendAtTheSameTime(requests);

        // then
        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsOnly(201);
        assertThat(accountRepository.count()).isEqualTo(8);
    }

    @Test
    @DisplayName("가입용 토큰을 발급한 지 10분이 지나면 401이다")
    void expiredSignupTokenIsUnauthenticated() throws Exception {
        // given
        Clock elevenMinutesAgo = Clock.fixed(Instant.now().minus(Duration.ofMinutes(11)), ZoneOffset.UTC);
        String expiredToken = new SignupTokenService(elevenMinutesAgo, JWT_SECRET)
                .issueSignupToken(SocialProvider.KAKAO, MEMBER_NUMBER, Optional.empty());

        // when
        ResultActions response = signUp(signupRequest(expiredToken));

        // then
        response.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_UNAUTHENTICATED"));
        assertThat(accountRepository.count()).isZero();
    }

    @Test
    @DisplayName("회원의 access 토큰에 sut_를 붙여도 가입용 토큰으로 쓸 수 없다")
    void accessTokenIsNotSignupToken() throws Exception {
        // given
        String accessToken = accessTokenService.issueAccessToken(7L);

        // when
        ResultActions response = signUp(signupRequest("sut_" + accessToken));

        // then
        response.andExpect(status().isUnauthorized());
        assertThat(accountRepository.count()).isZero();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            "nickname": "곰", "agreements": {"terms": true, "privacy": true}                    | nickname
            "nickname": " 곰 ", "agreements": {"terms": true, "privacy": true}                  | nickname
            "nickname": "열두글자를넘는아주긴닉네임", "agreements": {"terms": true, "privacy": true} | nickname
            "agreements": {"terms": true, "privacy": true}                                     | nickname
            "nickname": "장보는곰"                                                              | agreements
            "nickname": "장보는곰", "agreements": {"terms": false, "privacy": true}             | agreements.terms
            "nickname": "장보는곰", "agreements": {"terms": true, "privacy": false}             | agreements.privacy
            "nickname": "장보는곰", "agreements": {"privacy": true}                             | agreements.terms
            "nickname": "장보는곰", "agreements": {"terms": true}                               | agreements.privacy
            "nickname": "장보는곰", "agreements": {"terms": true, "privacy": true}, "defaults": {"region": "29"} | defaults.region
            "nickname": "장보는곰", "agreements": {"terms": true, "privacy": true}, "defaults": {"channel": "MART"} | defaults.channel
            "nickname": "장보는곰", "agreements": {"terms": true, "privacy": true}, "defaults": {"period": "2M"} | defaults.period
            """)
    @DisplayName("닉네임, 약관 동의, 비교 기본값이 맞지 않으면 400이고 계정을 만들지 않는다")
    void invalidInputIsValidationError(String fields, String invalidField) throws Exception {
        // when
        ResultActions response =
                signUp("{\"signupToken\": \"%s\", %s}".formatted(issueSignupToken(MEMBER_NUMBER), fields));

        // then
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"))
                .andExpect(jsonPath("$.errors[0].field").value(invalidField));
        assertThat(accountRepository.count()).isZero();
    }

    private String issueSignupToken(String memberNumber) {
        return signupTokenService.issueSignupToken(SocialProvider.KAKAO, memberNumber, Optional.of("bear@kakao.com"));
    }

    private static String signupRequest(String signupToken) {
        return """
                {"signupToken": "%s", "nickname": "장보는곰", "agreements": {"terms": true, "privacy": true}}
                """.formatted(signupToken);
    }

    private static String signupRequest(String signupToken, String guestToken) {
        return """
                {"signupToken": "%s", "nickname": "장보는곰", "guestToken": "%s",
                 "agreements": {"terms": true, "privacy": true}}
                """.formatted(signupToken, guestToken);
    }

    private ResultActions signUp(String requestBody) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody));
    }

    private ResultActions searchCatalog(String token) throws Exception {
        return mockMvc.perform(get(CATALOG_SEARCH).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private static String read(ResultActions response, String path) throws Exception {
        return JsonPath.read(response.andReturn().getResponse().getContentAsString(), path);
    }
}
