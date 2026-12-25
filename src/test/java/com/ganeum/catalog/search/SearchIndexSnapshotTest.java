package com.ganeum.catalog.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class SearchIndexSnapshotTest {

    private static final List<SearchableItem> ITEMS = List.of(
            new SearchableItem(1, 6, "라면", "라면", List.of()),
            new SearchableItem(2, 6, "컵라면", "컵라면", List.of()),
            new SearchableItem(3, 4, "계란", "계란", List.of("달걀")),
            new SearchableItem(4, 7, "콜라", "콜라", List.of()),
            new SearchableItem(5, 1, "브로콜리", "브로콜리", List.of()),
            new SearchableItem(6, 6, "두부", "두부", List.of()));

    private static final List<SearchableProduct> PRODUCTS = List.of(
            new SearchableProduct(10, 1, "신라면(5개입)", "5개"),
            new SearchableProduct(11, 3, "계란 등급란 10구", "10구"),
            new SearchableProduct(12, 6, "두부", "300g"),
            new SearchableProduct(13, 99, "주인 없는 상품", "1개"));

    private final SearchIndexSnapshot snapshot = SearchIndexSnapshot.build("test", ITEMS, PRODUCTS);

    @AfterEach
    void closeSnapshot() {
        snapshot.release();
    }

    @Test
    void aliasEqualToQueryPutsTheItemAboveItsProducts() {
        // when
        List<SearchResult> results = snapshot.search("달걀", null, 10);

        // then
        assertThat(results)
                .extracting(
                        SearchResult::type,
                        result -> result.item().id(),
                        SearchResult::match,
                        SearchResult::matchedAlias)
                .containsExactly(
                        tuple(SearchResultType.ITEM, 3L, MatchType.ALIAS, "달걀"),
                        tuple(SearchResultType.PRODUCT, 3L, MatchType.ALIAS, "달걀"));
        assertThat(results.getFirst().score()).isEqualTo(1.0);
    }

    @Test
    void queryContainingAnAliasMatchesThatAlias() {
        // when
        SearchResult egg = snapshot.search("국산달걀", null, 10).stream()
                .filter(result -> result.type() == SearchResultType.ITEM)
                .findFirst()
                .orElseThrow();

        // then
        assertThat(egg.item().id()).isEqualTo(3);
        assertThat(egg.match()).isEqualTo(MatchType.ALIAS);
    }

    @Test
    void productNameMatchCarriesItsItemAndSize() {
        // when
        SearchResult first = snapshot.search("신라면", null, 10).getFirst();

        // then
        assertThat(first.type()).isEqualTo(SearchResultType.PRODUCT);
        assertThat(first.match()).isEqualTo(MatchType.EXACT);
        assertThat(first.product().id()).isEqualTo(10);
        assertThat(first.product().size()).isEqualTo("5개");
        assertThat(first.item().id()).isEqualTo(1);
    }

    @Test
    void singleCharacterQueryFindsNamesContainingIt() {
        // when
        List<SearchResult> results = snapshot.search("콜", null, 10);

        // then
        assertThat(results).extracting(result -> result.item().id()).containsExactly(4L, 5L);
    }

    @Test
    void sharedGramsWithoutTheWholeQueryAreFuzzy() {
        // when
        SearchResult cupRamyun = snapshot.search("컵면", null, 10).getFirst();

        // then
        assertThat(cupRamyun.item().id()).isEqualTo(2);
        assertThat(cupRamyun.match()).isEqualTo(MatchType.FUZZY);
    }

    @Test
    void itemComesBeforeProductWithTheSameScore() {
        // when
        List<SearchResult> results = snapshot.search("두부", null, 10);

        // then
        assertThat(results)
                .extracting(SearchResult::type, SearchResult::score)
                .containsExactly(tuple(SearchResultType.ITEM, 1.0), tuple(SearchResultType.PRODUCT, 1.0));
    }

    @Test
    void productWithoutItsItemIsNotIndexed() {
        // when
        List<SearchResult> results = snapshot.search("주인 없는 상품", null, 10);

        // then
        assertThat(results).isEmpty();
    }

    @Test
    void releasedSnapshotCannotBeRetainedAgain() {
        // given
        SearchIndexSnapshot other = SearchIndexSnapshot.build("other", ITEMS, PRODUCTS);
        assertThat(other.tryRetain()).isTrue();
        other.release();
        other.release();

        // when
        boolean retainedAgain = other.tryRetain();

        // then
        assertThat(retainedAgain).isFalse();
    }
}
