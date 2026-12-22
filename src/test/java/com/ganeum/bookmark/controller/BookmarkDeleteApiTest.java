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

@DisplayName("북마크 삭제 API")
class BookmarkDeleteApiTest extends BookmarkApiTestSupport {

    @Test
    @DisplayName("고른 북마크만 지우고, 이미 지운 북마크를 다시 지우면 404다")
    void deleteRemovesOnlyThatBookmark() throws Exception {
        String egg = ITEMS + "/" + addItemAndGetId(EGG_30);
        addItemAndGetId(RAMEN_5);
        String shinRamen = PRODUCTS + "/" + addProductAndGetId(SHIN_RAMEN);

        deleteBookmark(token, egg)
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        deleteBookmark(token, shinRamen).andExpect(status().isNoContent());

        assertThat(labels(token, ITEMS)).containsExactly("라면 5개");
        assertThat(labels(token, PRODUCTS)).isEmpty();
        deleteBookmark(token, egg)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ERR_NOT_FOUND"));
    }

    @Test
    @DisplayName("다른 계정이 내 북마크를 지우려 하면 403이고, 북마크는 그대로 남는다")
    void otherAccountCannotDeleteMyBookmarks() throws Exception {
        String otherToken = issueGuestToken();
        String myEgg = ITEMS + "/" + addItemAndGetId(EGG_30);
        String myShinRamen = PRODUCTS + "/" + addProductAndGetId(SHIN_RAMEN);

        for (String myBookmark : List.of(myEgg, myShinRamen)) {
            deleteBookmark(otherToken, myBookmark)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ERR_FORBIDDEN"));
        }

        assertThat(labels(token, ITEMS)).containsExactly("계란 30구");
        assertThat(labels(token, PRODUCTS)).containsExactly("신라면(5개입)");
    }

    @Test
    @DisplayName("같은 북마크를 동시에 지워도 모두 204나 404이고, 북마크는 남지 않는다")
    void concurrentDeletesOfTheSameBookmarkNeverFail() throws Exception {
        String egg = ITEMS + "/" + addItemAndGetId(EGG_30);
        String shinRamen = PRODUCTS + "/" + addProductAndGetId(SHIN_RAMEN);

        for (String bookmark : List.of(egg, shinRamen)) {
            assertThat(sendAtTheSameTime(8, () -> deleteBookmark(token, bookmark)))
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
        int shinRamenId = addProductAndGetId(SHIN_RAMEN);

        deleteBookmark(token, ITEMS + "/" + shinRamenId).andExpect(status().isNotFound());
        deleteBookmark(token, PRODUCTS + "/" + (shinRamenId + 1)).andExpect(status().isNotFound());
        deleteBookmark(token, PRODUCTS + "/abc")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"));

        assertThat(dslContext.fetchCount(BOOKMARK_PRODUCT)).isEqualTo(1);
    }
}
