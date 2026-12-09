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
        SearchResult first = search("라면", null).getFirst();

        assertThat(first.type()).isEqualTo(SearchResultType.ITEM);
        assertThat(first.item().id()).isEqualTo(115);
        assertThat(first.match()).isEqualTo(MatchType.EXACT);
        assertThat(first.score()).isEqualTo(1.0);
    }

    @Test
    void aliasFindsTheItemItBelongsTo() {
        SearchResult first = search("달걀", null).getFirst();

        assertThat(first.item().id()).isEqualTo(50);
        assertThat(first.match()).isEqualTo(MatchType.ALIAS);
        assertThat(first.matchedAlias()).isEqualTo("달걀");
    }

    @Test
    void retiredItemIsNotFoundButTheItemOwningItsNameAsAliasIs() {
        List<SearchResult> results = search("삼겹살", null);

        assertThat(results).extracting(result -> result.item().id()).doesNotContain(51L);
        assertThat(results.getFirst().item().id()).isEqualTo(235);
    }

    @Test
    void productNameFindsTheProductFirst() {
        SearchResult first = search("신라면", null).getFirst();

        assertThat(first.type()).isEqualTo(SearchResultType.PRODUCT);
        assertThat(first.product().id()).isEqualTo(79);
        assertThat(first.product().size()).isEqualTo("5개");
        assertThat(first.match()).isEqualTo(MatchType.EXACT);
    }

    @Test
    void spacingInTheQueryDoesNotMatter() {
        List<SearchResult> spaced = search("서울 우유", null);

        assertThat(spaced).isEqualTo(search("서울우유", null));
        assertThat(spaced)
                .filteredOn(result -> result.match() == MatchType.EXACT)
                .extracting(result -> result.product().id())
                .contains(204L, 205L);
    }

    @Test
    void categoryFilterKeepsOnlyThatCategory() {
        List<SearchResult> results = search("라면", 1L);

        assertThat(results).extracting(result -> result.item().id()).doesNotContain(115L);
    }

    @Test
    void scoresAreRelativeToTheTopResultAndDescending() {
        List<SearchResult> results = search("우유", null);

        assertThat(results.getFirst().score()).isEqualTo(1.0);
        assertThat(results)
                .extracting(SearchResult::score)
                .isSortedAccordingTo((left, right) -> Double.compare(right, left));
        assertThat(results).allSatisfy(result -> assertThat(result.score()).isBetween(0.0, 1.0));
    }

    @Test
    void queryWithoutLettersFindsNothing() {
        assertThat(search(" (!) ", null)).isEmpty();
    }

    private List<SearchResult> search(String query, Long categoryId) {
        return catalogSearchService.search(query, categoryId, 20).items();
    }
}
