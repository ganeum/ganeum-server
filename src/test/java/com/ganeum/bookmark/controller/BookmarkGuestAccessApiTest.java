package com.ganeum.bookmark.controller;

import static com.ganeum.global.jooq.Tables.BOOKMARK_ITEM;
import static com.ganeum.global.jooq.Tables.BOOKMARK_PRODUCT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

@DisplayName("비회원의 북마크 요청")
class BookmarkGuestAccessApiTest extends BookmarkApiTestSupport {

    @Test
    @DisplayName("비회원은 북마크를 추가하거나 보거나 지울 수 없다")
    void guestCannotUseBookmarks() throws Exception {
        // given
        String guestToken = issueGuestToken();

        // when
        List<ResultActions> responses = List.of(
                addItem(guestToken, EGG_30),
                addProduct(guestToken, SHIN_RAMEN),
                listBookmarks(guestToken, ITEMS),
                listBookmarks(guestToken, PRODUCTS),
                deleteBookmark(guestToken, ITEMS + "/1"),
                deleteBookmark(guestToken, PRODUCTS + "/1"));

        // then
        for (ResultActions response : responses) {
            response.andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ERR_FORBIDDEN"));
        }
        assertThat(dslContext.fetchCount(BOOKMARK_ITEM)).isZero();
        assertThat(dslContext.fetchCount(BOOKMARK_PRODUCT)).isZero();
    }
}
