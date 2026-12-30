package com.ganeum.source.online;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.catalog.AmountUnit;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class WaitingReasonTest {

    static final ItemCandidate LOTION = ItemCandidate.of(197, "로션", "로션", List.of(), "ML", false);
    static final ItemCandidate DUMPLING = ItemCandidate.of(106, "냉동만두", "냉동만두", List.of("만두"), "G", false);
    static final ItemCandidate COLA = ItemCandidate.of(161, "콜라", "콜라", List.of(), "ML", false);
    static final ItemCandidate BEEF = ItemCandidate.of(53, "한우", "한우", List.of(), "G", true);

    @Test
    @DisplayName("같은 이름의 판매글이 5개 이상이고 품목과 브랜드가 분명하면 승인할 목록에 올린다")
    void clearGroupNeedsApproval() {
        // given
        List<String> listingNames = List.of(
                "【라운드랩】 라운드랩 독도 로션 200ml",
                "[뷰티나라] 라운드랩 독도 로션 200ml",
                "라운드랩 독도 로션 200ml 2개",
                "라운드랩 독도 로션 200ml 3개",
                "라운드랩 독도 로션 200ml (51588308)");

        // when, then
        assertThat(WaitingReason.of(LOTION, name("라운드랩독도로션", AmountUnit.ML), listings(listingNames)))
                .isEqualTo(WaitingReason.NEEDS_APPROVAL);
    }

    @Test
    @DisplayName("조금이라도 애매하면 이유와 함께 관리자에게 보낸다")
    void unclearGroupWaits() {
        assertThat(reasonOf(LOTION, "라운드랩독도로션", AmountUnit.ML, "라운드랩 독도 로션 200ml", 4))
                .isEqualTo(WaitingReason.FEW_LISTINGS);
        assertThat(reasonOf(BEEF, "횡성한우등심", AmountUnit.G, "횡성 한우 등심 200g", 5)).isEqualTo(WaitingReason.KAMIS_ITEM);
        assertThat(reasonOf(LOTION, "라운드랩독도로션", AmountUnit.G, "라운드랩 독도 로션 200g", 5))
                .isEqualTo(WaitingReason.OTHER_UNIT);
        assertThat(reasonOf(LOTION, "ahc아이크림", AmountUnit.ML, "AHC 아이크림 30ml", 5))
                .isEqualTo(WaitingReason.NO_ITEM_NAME);
        assertThat(reasonOf(LOTION, "로션", AmountUnit.ML, "로션 200ml", 5)).isEqualTo(WaitingReason.GENERIC_NAME);
        assertThat(reasonOf(DUMPLING, "오뚜기냉동만두피", AmountUnit.G, "오뚜기 냉동만두피 300g", 5))
                .isEqualTo(WaitingReason.OTHER_ITEM);
    }

    @Test
    @DisplayName("이름에 아는 브랜드가 없거나 다른 회사의 브랜드가 둘 있으면 승인할 목록에 올리지 않는다")
    void unclearBrandWaits() {
        assertThat(reasonOf(COLA, "대용량콜라", AmountUnit.ML, "대용량 콜라 500ml", 5)).isEqualTo(WaitingReason.NO_BRAND);
        assertThat(reasonOf(COLA, "코카콜라롯데칠성펩시", AmountUnit.ML, "코카콜라 롯데칠성 펩시 500ml", 5))
                .isEqualTo(WaitingReason.MANY_BRANDS);
    }

    @Test
    @DisplayName("회사 이름과 그 회사의 제품 이름이 함께 있으면 브랜드 하나로 본다")
    void companyAndItsProductAreOneBrand() {
        // given
        List<String> listingNames = List.of(
                "롯데칠성 펩시 콜라 500ml",
                "롯데칠성 펩시 콜라 500ml 2개",
                "【롯데칠성】 롯데칠성 펩시 콜라 500ml",
                "롯데칠성 펩시 콜라 500ml 6개",
                "롯데칠성 펩시 콜라 500ml 20개");

        // when, then
        assertThat(WaitingReason.of(COLA, name("롯데칠성펩시콜라", AmountUnit.ML), listings(listingNames)))
                .isEqualTo(WaitingReason.NEEDS_APPROVAL);
    }

    @Test
    @DisplayName("이름이 같아도 브랜드 표시가 다르면 승인할 목록에 올리지 않는다")
    void differentBrandsWait() {
        // given
        List<String> listingNames =
                List.of("【가】 달바 로션 200ml", "【가】 달바 로션 200ml 2개", "【나】 달바 로션 200ml", "달바 로션 200ml", "달바 로션 200ml 3개");

        // when, then
        assertThat(WaitingReason.of(LOTION, name("달바로션", AmountUnit.ML), listings(listingNames)))
                .isEqualTo(WaitingReason.MANY_BRANDS);
    }

    @Test
    @DisplayName("한 판매자가 번호만 바꿔 여러 번 올린 글뿐이면 승인할 목록에 올리지 않는다")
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
                .isEqualTo(WaitingReason.REPEATED_LISTING);
    }

    @Test
    @DisplayName("한 개 값이 세 배 넘게 차이 나면 묶음 수를 잘못 읽었을 수 있어서 승인할 목록에 올리지 않는다")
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
                .isEqualTo(WaitingReason.MIXED_PRICE);
    }

    private static List<GroupedListing> listings(List<String> listingNames) {
        return listingNames.stream().map(name -> listing(name, 9_000)).toList();
    }

    private static GroupedListing listing(String name, int unitPrice) {
        return new GroupedListing(name, BigDecimal.valueOf(unitPrice));
    }

    private static WaitingReason reasonOf(
            ItemCandidate item, String cleanName, AmountUnit unit, String listingName, int listingCount) {
        return WaitingReason.of(item, name(cleanName, unit), listings(Collections.nCopies(listingCount, listingName)));
    }

    private static ListingName name(String cleanName, AmountUnit unit) {
        return new ListingName(cleanName, cleanName, BigDecimal.valueOf(200), unit, 1);
    }
}
