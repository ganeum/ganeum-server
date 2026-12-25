package com.ganeum.catalog.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.catalog.CatalogFixture;
import com.ganeum.catalog.service.CatalogSearchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class SearchApiTest extends IntegrationTestSupport {

    @Autowired
    CatalogSearchService catalogSearchService;

    String token;

    @BeforeEach
    void loadCatalog() throws Exception {
        CatalogFixture.load(dslContext);
        catalogSearchService.rebuild();
        token = issueGuestToken();
    }

    @Test
    void productNameFindsTheProductWithItsItem() throws Exception {
        // when
        ResultActions response = search(get("/api/v1/search").param("q", "신라면").param("limit", "3"));

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(3))
                .andExpect(jsonPath("$.data.items[0].type").value("PRODUCT"))
                .andExpect(jsonPath("$.data.items[0].match").value("EXACT"))
                .andExpect(jsonPath("$.data.items[0].score").value(1.0))
                .andExpect(jsonPath("$.data.items[0].matchedAlias").value(nullValue()))
                .andExpect(jsonPath("$.data.items[0].item.id").value(115))
                .andExpect(jsonPath("$.data.items[0].product.id").value(79))
                .andExpect(jsonPath("$.data.items[0].product.size").value("5개"));
    }

    @Test
    void aliasFindsTheItemAndTellsWhichAliasMatched() throws Exception {
        // when
        ResultActions response = search(get("/api/v1/search").param("q", "달걀"));

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].type").value("ITEM"))
                .andExpect(jsonPath("$.data.items[0].match").value("ALIAS"))
                .andExpect(jsonPath("$.data.items[0].matchedAlias").value("달걀"))
                .andExpect(jsonPath("$.data.items[0].item.id").value(50))
                .andExpect(jsonPath("$.data.items[0].product").value(nullValue()));
    }

    @Test
    void missingOrTooLongQueryAndLimitOutOfRangeAreValidationErrors() throws Exception {
        // when
        ResultActions missingQuery = search(get("/api/v1/search"));
        ResultActions tooLongQuery = search(get("/api/v1/search").param("q", "가".repeat(51)));
        ResultActions tooLargeLimit =
                search(get("/api/v1/search").param("q", "라면").param("limit", "51"));

        // then
        missingQuery
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"))
                .andExpect(jsonPath("$.errors[0].field").value("q"));
        tooLongQuery.andExpect(status().isBadRequest());
        tooLargeLimit
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("limit"));
    }

    @Test
    void requestWithoutTokenIsUnauthenticated() throws Exception {
        // when
        ResultActions response = mockMvc.perform(get("/api/v1/search").param("q", "라면"));

        // then
        response.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_UNAUTHENTICATED"));
    }

    private ResultActions search(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
