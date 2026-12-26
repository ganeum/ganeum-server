package com.ganeum.bookmark.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.account.entity.SocialProvider;
import com.ganeum.account.service.SignupTokenService;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class BookmarkOwnerChangeApiTest extends BookmarkApiTestSupport {

    static final String MEMBER_NUMBER = "4123456789";

    @Autowired
    SignupTokenService signupTokenService;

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
