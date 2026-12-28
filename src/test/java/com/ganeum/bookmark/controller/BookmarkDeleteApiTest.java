package com.ganeum.bookmark.controller;

import static com.ganeum.global.jooq.Tables.BOOKMARK_ITEM;
import static com.ganeum.global.jooq.Tables.BOOKMARK_PRODUCT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;

@DisplayName("북마크 삭제 API")
class BookmarkDeleteApiTest extends BookmarkApiTestSupport {

    @Test
    @DisplayName("고른 북마크만 지우고, 이미 지운 북마크를 다시 지우면 404다")
    void deleteRemovesOnlyThatBookmark() throws Exception {
        // given
        String egg = ITEMS + "/" + addItemAndGetId(EGG_30);
        addItemAndGetId(RAMEN_5);
        String shinRamen = PRODUCTS + "/" + addProductAndGetId(SHIN_RAMEN);

        // when
        ResultActions deletedEgg = deleteBookmark(token, egg);
        ResultActions deletedShinRamen = deleteBookmark(token, shinRamen);

        // then
        deletedEgg.andExpect(status().isNoContent()).andExpect(content().string(""));
        deletedShinRamen.andExpect(status().isNoContent());
        assertThat(labels(token, ITEMS)).containsExactly("라면 5개");
        assertThat(labels(token, PRODUCTS)).isEmpty();

        // when: 이미 지운 북마크를 다시 지운다
        ResultActions deletedAgain = deleteBookmark(token, egg);

        // then
        deletedAgain
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ERR_NOT_FOUND"));
    }

    @Test
    @DisplayName("다른 계정이 내 북마크를 지우려 하면 403이고, 북마크는 그대로 남는다")
    void otherAccountCannotDeleteMyBookmarks() throws Exception {
        // given
        String otherToken = accessTokenService.issueAccessToken(OTHER_MEMBER_ID);
        String myEgg = ITEMS + "/" + addItemAndGetId(EGG_30);
        String myShinRamen = PRODUCTS + "/" + addProductAndGetId(SHIN_RAMEN);

        // when
        ResultActions eggResponse = deleteBookmark(otherToken, myEgg);
        ResultActions shinRamenResponse = deleteBookmark(otherToken, myShinRamen);

        // then
        for (ResultActions response : List.of(eggResponse, shinRamenResponse)) {
            response.andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ERR_FORBIDDEN"));
        }
        assertThat(labels(token, ITEMS)).containsExactly("계란 30구");
        assertThat(labels(token, PRODUCTS)).containsExactly("신라면(5개입)");
    }

    @Test
    @DisplayName("같은 북마크를 동시에 지워도 모두 204나 404이고, 북마크는 남지 않는다")
    void concurrentDeletesOfTheSameBookmarkNeverFail() throws Exception {
        // given
        String egg = ITEMS + "/" + addItemAndGetId(EGG_30);
        String shinRamen = PRODUCTS + "/" + addProductAndGetId(SHIN_RAMEN);

        // when
        List<MockHttpServletResponse> eggResponses = sendAtTheSameTime(8, () -> deleteBookmark(token, egg));
        List<MockHttpServletResponse> shinRamenResponses = sendAtTheSameTime(8, () -> deleteBookmark(token, shinRamen));

        // then
        for (List<MockHttpServletResponse> responses : List.of(eggResponses, shinRamenResponses)) {
            assertThat(responses)
                    .extracting(MockHttpServletResponse::getStatus)
                    .contains(204)
                    .isSubsetOf(204, 404);
        }

        assertThat(dslContext.fetchCount(BOOKMARK_ITEM)).isZero();
        assertThat(dslContext.fetchCount(BOOKMARK_PRODUCT)).isZero();
    }

    @Test
    @DisplayName("번호가 같아도 다른 종류의 북마크는 지우지 않고, 숫자가 아닌 번호는 400이다")
    void deleteLooksUpTheIdInThePathsOwnTable() throws Exception {
        // given
        int shinRamenId = addProductAndGetId(SHIN_RAMEN);

        // when
        ResultActions sameIdInItems = deleteBookmark(token, ITEMS + "/" + shinRamenId);
        ResultActions missingId = deleteBookmark(token, PRODUCTS + "/" + (shinRamenId + 1));
        ResultActions idThatIsNotNumber = deleteBookmark(token, PRODUCTS + "/abc");

        // then
        sameIdInItems.andExpect(status().isNotFound());
        missingId.andExpect(status().isNotFound());
        idThatIsNotNumber
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"));

        assertThat(dslContext.fetchCount(BOOKMARK_PRODUCT)).isEqualTo(1);
    }
}
