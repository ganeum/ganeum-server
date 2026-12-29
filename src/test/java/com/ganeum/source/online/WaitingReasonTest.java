package com.ganeum.source.online;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.catalog.AmountUnit;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class WaitingReasonTest {

    static final ItemCandidate LOTION = ItemCandidate.of(197, "로션", "로션", List.of(), "ML", false);
    static final ItemCandidate DUMPLING = ItemCandidate.of(106, "냉동만두", "냉동만두", List.of("만두"), "G", false);
    static final ItemCandidate BEEF = ItemCandidate.of(53, "한우", "한우", List.of(), "G", true);

    @Test
    @DisplayName("같은 이름의 판매글이 5개 이상이고 품목과 브랜드가 분명하면 저절로 등록한다")
    void clearGroupIsRegistered() {
        // given
        List<String> listingNames = List.of(
                "【라운드랩】 라운드랩 독도 로션 200ml",
                "[뷰티나라] 라운드랩 독도 로션 200ml",
                "라운드랩 독도 로션 200ml 2개",
                "라운드랩 독도 로션 200ml 3개",
                "라운드랩 독도 로션 200ml (51588308)");

        // when, then
        assertThat(WaitingReason.of(LOTION, name("라운드랩독도로션", AmountUnit.ML), listings(listingNames)))
                .isEmpty();
    }

    @Test
    @DisplayName("조금이라도 애매하면 이유와 함께 관리자에게 보낸다")
    void unclearGroupWaits() {
        assertThat(reasonOf(LOTION, "라운드랩독도로션", AmountUnit.ML, "라운드랩 독도 로션 200ml", 4))
                .contains(WaitingReason.FEW_LISTINGS);
        assertThat(reasonOf(BEEF, "횡성한우등심", AmountUnit.G, "횡성 한우 등심 200g", 5)).contains(WaitingReason.KAMIS_ITEM);
        assertThat(reasonOf(LOTION, "라운드랩독도로션", AmountUnit.G, "라운드랩 독도 로션 200g", 5))
                .contains(WaitingReason.OTHER_UNIT);
        assertThat(reasonOf(LOTION, "ahc아이크림", AmountUnit.ML, "AHC 아이크림 30ml", 5))
                .contains(WaitingReason.NO_ITEM_NAME);
        assertThat(reasonOf(LOTION, "로션", AmountUnit.ML, "로션 200ml", 5)).contains(WaitingReason.GENERIC_NAME);
        assertThat(reasonOf(DUMPLING, "오뚜기냉동만두피", AmountUnit.G, "오뚜기 냉동만두피 300g", 5))
                .contains(WaitingReason.OTHER_ITEM);
    }

    @Test
    @DisplayName("이름이 같아도 브랜드 표시가 다르면 등록하지 않는다")
    void differentBrandsWait() {
        // given
        List<String> listingNames =
                List.of("【가】 순한 로션 200ml", "【가】 순한 로션 200ml 2개", "【나】 순한 로션 200ml", "순한 로션 200ml", "순한 로션 200ml 3개");

        // when, then
        assertThat(WaitingReason.of(LOTION, name("순한로션", AmountUnit.ML), listings(listingNames)))
                .contains(WaitingReason.MANY_BRANDS);
    }

    @Test
    @DisplayName("한 판매자가 번호만 바꿔 여러 번 올린 글뿐이면 등록하지 않는다")
    void repeatedListingWaits() {
        // given
        List<String> listingNames = List.of(
                "라운드랩 독도 로션 200ml_61021 (53824420)",
                "라운드랩 독도 로션 200ml_61022 (53824421)",
                "라운드랩 독도 로션 200ml_61023 (53824422)",
                "라운드랩 독도 로션 200ml_61024 (53824423)",
                "라운드랩 독도 로션 200ml_61025 (53824424)");

        // when, then
        assertThat(WaitingReason.of(LOTION, name("라운드랩독도로션", AmountUnit.ML), listings(listingNames)))
                .contains(WaitingReason.REPEATED_LISTING);
    }

    @Test
    @DisplayName("한 개 값이 세 배 넘게 차이 나면 묶음 수를 잘못 읽었을 수 있어서 등록하지 않는다")
    void mixedPricesWait() {
        // given: 마지막 판매글은 이름에 적지 않은 열 개 묶음이다
        List<GroupedListing> listings = List.of(
                listing("라운드랩 독도 로션 200ml", 9_000),
                listing("라운드랩 독도 로션 200ml 2개", 8_500),
                listing("라운드랩 독도 로션 200ml 3개", 8_000),
                listing("라운드랩 독도 로션 200ml 4개", 8_000),
                listing("[공식] 라운드랩 독도 로션 200ml", 80_000));

        // when, then
        assertThat(WaitingReason.of(LOTION, name("라운드랩독도로션", AmountUnit.ML), listings))
                .contains(WaitingReason.MIXED_PRICE);
    }

    private static List<GroupedListing> listings(List<String> listingNames) {
        return listingNames.stream().map(name -> listing(name, 9_000)).toList();
    }

    private static GroupedListing listing(String name, int unitPrice) {
        return new GroupedListing(name, BigDecimal.valueOf(unitPrice));
    }

    private static Optional<WaitingReason> reasonOf(
            ItemCandidate item, String cleanName, AmountUnit unit, String listingName, int listingCount) {
        return WaitingReason.of(item, name(cleanName, unit), listings(Collections.nCopies(listingCount, listingName)));
    }

    private static ListingName name(String cleanName, AmountUnit unit) {
        return new ListingName(cleanName, cleanName, BigDecimal.valueOf(200), unit, 1);
    }
}
