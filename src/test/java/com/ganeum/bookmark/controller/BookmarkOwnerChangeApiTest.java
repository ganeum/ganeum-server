package com.ganeum.bookmark.controller;

import static com.ganeum.global.jooq.Tables.BOOKMARK_ITEM;
import static com.ganeum.global.jooq.Tables.BOOKMARK_PRODUCT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.KakaoApiStub;
import com.ganeum.account.entity.Account;
import com.ganeum.account.entity.AccountKind;
import com.ganeum.account.entity.SocialProvider;
import com.ganeum.account.repository.command.AccountRepository;
import com.ganeum.account.service.GuestMergeService;
import com.ganeum.account.service.SignupTokenService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

class BookmarkOwnerChangeApiTest extends BookmarkApiTestSupport {

    static final String MEMBER_NUMBER = "4123456789";
    static final String UNKNOWN_GUEST_TOKEN = "gst_nobody";

    @Autowired
    SignupTokenService signupTokenService;

    @Autowired
    GuestMergeService guestMergeService;

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    TransactionTemplate transactionTemplate;

    @Test
    @DisplayName("비회원으로 만든 북마크는 가입한 뒤에도 그대로 보인다")
    void bookmarksRemainAfterSignup() throws Exception {
        // given
        addItem(token, EGG_30).andExpect(status().isCreated());
        addProduct(token, SHIN_RAMEN).andExpect(status().isCreated());

        // when
        String accessToken = signUpAndGetAccessToken(token);

        // then
        assertThat(labels(accessToken, ITEMS)).containsExactly("계란 30구");
        assertThat(labels(accessToken, PRODUCTS)).containsExactly("신라면(5개입)");
    }

    @Test
    @DisplayName("비회원으로 쓰다가 기존 계정으로 로그인하면 북마크가 회원 계정으로 옮겨지고 비회원 계정은 사라진다")
    void bookmarksMoveToMemberOnLogin() throws Exception {
        // given
        String memberToken = signUpAndGetAccessToken(UNKNOWN_GUEST_TOKEN);
        addItem(memberToken, RAMEN_5).andExpect(status().isCreated());
        addItem(token, EGG_30).andExpect(status().isCreated());
        addProduct(token, SHIN_RAMEN).andExpect(status().isCreated());

        // when
        ResultActions response = login(token);

        // then
        String accessToken = read(
                response.andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.status").value("SIGNED_IN")),
                "$.data.accessToken");
        assertThat(labels(accessToken, ITEMS)).containsExactly("계란 30구", "라면 5개");
        assertThat(labels(accessToken, PRODUCTS)).containsExactly("신라면(5개입)");
        assertThat(accountRepository.findAll())
                .singleElement()
                .extracting(Account::getKind)
                .isEqualTo(AccountKind.MEMBER);
        listBookmarks(token, ITEMS).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("회원에게 이미 있는 북마크는 회원 것을 남기고, 겹치지 않는 북마크만 옮긴다")
    void duplicateBookmarksAreNotMoved() throws Exception {
        // given
        String memberToken = signUpAndGetAccessToken(UNKNOWN_GUEST_TOKEN);
        int memberEggId = read(addItem(memberToken, EGG_30), "$.data.id");
        int memberRamenId = read(addProduct(memberToken, SHIN_RAMEN), "$.data.id");
        addItem(token, EGG_30).andExpect(status().isCreated());
        int guestEggId = addItemAndGetId(EGG_10);
        addProduct(token, SHIN_RAMEN).andExpect(status().isCreated());
        int guestRamenId = addProductAndGetId(SHIN_RAMEN_PAIR);

        // when
        login(token).andExpect(status().isOk());

        // then
        assertThat(BookmarkOwnerChangeApiTest.<List<Integer>>read(
                        listBookmarks(memberToken, ITEMS), "$.data.items[*].id"))
                .containsExactly(guestEggId, memberEggId);
        assertThat(BookmarkOwnerChangeApiTest.<List<Integer>>read(
                        listBookmarks(memberToken, PRODUCTS), "$.data.items[*].id"))
                .containsExactly(guestRamenId, memberRamenId);
        assertThat(dslContext.fetchCount(BOOKMARK_ITEM)).isEqualTo(2);
        assertThat(dslContext.fetchCount(BOOKMARK_PRODUCT)).isEqualTo(2);
    }

    @Test
    @DisplayName("같은 비회원 토큰으로 로그인이 동시에 와도 모두 로그인되고 북마크는 한 번만 옮겨진다")
    void simultaneousLoginsMoveBookmarksOnce() throws Exception {
        // given
        String memberToken = signUpAndGetAccessToken(UNKNOWN_GUEST_TOKEN);
        addItem(token, EGG_30).andExpect(status().isCreated());
        kakaoAcceptsToken();

        // when
        List<MockHttpServletResponse> responses = sendAtTheSameTime(5, () -> sendLogin(token));

        // then
        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsOnly(200);
        assertThat(labels(memberToken, ITEMS)).containsExactly("계란 30구");
        assertThat(accountRepository.count()).isOne();
    }

    @Test
    @DisplayName("처음 로그인하는 사람이면 가입하기 전까지 비회원 계정과 북마크를 그대로 둔다")
    void guestIsKeptUntilSignup() throws Exception {
        // given
        addItem(token, EGG_30).andExpect(status().isCreated());

        // when
        ResultActions response = login(token);

        // then
        response.andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("SIGNUP_REQUIRED"));
        assertThat(labels(token, ITEMS)).containsExactly("계란 30구");
    }

    @Test
    @DisplayName("옮기는 중에 실패하면 북마크와 비회원 계정이 모두 옮기기 전으로 돌아간다")
    void failedMoveLeavesGuestUntouched() throws Exception {
        // given
        addItem(token, EGG_30).andExpect(status().isCreated());
        Account guest = accountRepository.findAll().getFirst();

        // when, then
        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(transaction -> {
                    guestMergeService.mergeIntoMember(token, MISSING_ID);
                    throw new IllegalStateException("옮긴 뒤에 난 오류");
                }))
                .isInstanceOf(IllegalStateException.class);
        assertThat(accountRepository.existsById(guest.getId())).isTrue();
        assertThat(labels(token, ITEMS)).containsExactly("계란 30구");
    }

    private ResultActions login(String guestToken) throws Exception {
        kakaoAcceptsToken();
        return sendLogin(guestToken);
    }

    private static void kakaoAcceptsToken() {
        KAKAO_API.respond(KakaoApiStub.TOKEN_INFO, 200, """
                {"id": %s, "expires_in": 7199, "app_id": %d}
                """.formatted(MEMBER_NUMBER, KAKAO_APP_ID));
        KAKAO_API.respond(KakaoApiStub.USER_INFO, 200, """
                {"id": %s}
                """.formatted(MEMBER_NUMBER));
    }

    private ResultActions sendLogin(String guestToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/social")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"provider": "KAKAO", "token": "kakao-token", "guestToken": "%s"}
                        """.formatted(guestToken)));
    }

    private String signUpAndGetAccessToken(String guestToken) throws Exception {
        String signupToken = signupTokenService.issueSignupToken(SocialProvider.KAKAO, MEMBER_NUMBER, Optional.empty());
        ResultActions response = mockMvc.perform(post("/api/v1/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"signupToken": "%s", "nickname": "장보는곰", "guestToken": "%s",
                         "agreements": {"terms": true, "privacy": true}}
                        """.formatted(signupToken, guestToken)));
        return read(response.andExpect(status().isCreated()), "$.data.accessToken");
    }
}
