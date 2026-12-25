package com.ganeum.catalog.search;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.catalog.CatalogFixture;
import com.ganeum.catalog.service.CatalogSearchService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CatalogSearchTest extends IntegrationTestSupport {

    @Autowired
    CatalogSearchService catalogSearchService;

    @BeforeEach
    void loadCatalog() {
        CatalogFixture.load(dslContext);
        catalogSearchService.rebuild();
    }

    @Test
    void itemNameFindsTheItemFirst() {
        // when
        SearchResult first = search("라면", null).getFirst();

        // then
        assertThat(first.type()).isEqualTo(SearchResultType.ITEM);
        assertThat(first.item().id()).isEqualTo(115);
        assertThat(first.match()).isEqualTo(MatchType.EXACT);
        assertThat(first.score()).isEqualTo(1.0);
    }

    @Test
    void aliasFindsTheItemItBelongsTo() {
        // when
        SearchResult first = search("달걀", null).getFirst();

        // then
        assertThat(first.item().id()).isEqualTo(50);
        assertThat(first.match()).isEqualTo(MatchType.ALIAS);
        assertThat(first.matchedAlias()).isEqualTo("달걀");
    }

    @Test
    void retiredItemIsNotFoundButTheItemOwningItsNameAsAliasIs() {
        // when
        List<SearchResult> results = search("삼겹살", null);

        // then
        assertThat(results).extracting(result -> result.item().id()).doesNotContain(51L);
        assertThat(results.getFirst().item().id()).isEqualTo(235);
    }

    @Test
    void productNameFindsTheProductFirst() {
        // when
        SearchResult first = search("신라면", null).getFirst();

        // then
        assertThat(first.type()).isEqualTo(SearchResultType.PRODUCT);
        assertThat(first.product().id()).isEqualTo(79);
        assertThat(first.product().size()).isEqualTo("5개");
        assertThat(first.match()).isEqualTo(MatchType.EXACT);
    }

    @Test
    void spacingInTheQueryDoesNotMatter() {
        // when
        List<SearchResult> spaced = search("서울 우유", null);
        List<SearchResult> unspaced = search("서울우유", null);

        // then
        assertThat(spaced).isEqualTo(unspaced);
        assertThat(spaced)
                .filteredOn(result -> result.match() == MatchType.EXACT)
                .extracting(result -> result.product().id())
                .contains(204L, 205L);
    }

    @Test
    void categoryFilterKeepsOnlyThatCategory() {
        // when
        List<SearchResult> results = search("라면", 1L);

        // then
        assertThat(results).extracting(result -> result.item().id()).doesNotContain(115L);
    }

    @Test
    void scoresAreRelativeToTheTopResultAndDescending() {
        // when
        List<SearchResult> results = search("우유", null);

        // then
        assertThat(results.getFirst().score()).isEqualTo(1.0);
        assertThat(results)
                .extracting(SearchResult::score)
                .isSortedAccordingTo((left, right) -> Double.compare(right, left));
        assertThat(results).allSatisfy(result -> assertThat(result.score()).isBetween(0.0, 1.0));
    }

    @Test
    void queryWithoutLettersFindsNothing() {
        // when
        List<SearchResult> results = search(" (!) ", null);

        // then
        assertThat(results).isEmpty();
    }

    private List<SearchResult> search(String query, Long categoryId) {
        return catalogSearchService.search(query, categoryId, 20).items();
    }
}
