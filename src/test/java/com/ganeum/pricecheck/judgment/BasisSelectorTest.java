package com.ganeum.pricecheck.judgment;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.catalog.JudgeBand;
import com.ganeum.catalog.ProductSource;
import com.ganeum.pricecheck.judgment.Basis.ItemRange;
import com.ganeum.pricecheck.judgment.Basis.ReferencePrice;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("판정 근거 고르기")
class BasisSelectorTest {

    static final LocalDate AS_OF = LocalDate.of(2026, 12, 4);
    static final ReferencePrice CHAMGAGYEOK = price(JudgmentSource.CHAMGAGYEOK, SampleKind.STORES, 316, false);
    static final ReferencePrice KAMIS = price(JudgmentSource.KAMIS, SampleKind.MARKETS, 48, false);
    static final ReferencePrice ONLINE = price(JudgmentSource.ONLINE, SampleKind.POSTS, 31, false);
    static final ReferencePrice FEW_ONLINE = price(JudgmentSource.ONLINE, SampleKind.POSTS, 4, true);
    static final ItemRange RANGE =
            new ItemRange(ProductSource.CHAMGAGYEOK, BigDecimal.valueOf(616), BigDecimal.valueOf(1160), 22, AS_OF);

    @Test
    @DisplayName("매장 가격을 맨 앞에 두고, 온라인 가격은 뒤에 따로 둔다")
    void storeComesFirst() {
        // when, then
        assertThat(BasisSelector.select(Optional.of(CHAMGAGYEOK), Optional.of(ONLINE), Optional.of(RANGE)))
                .containsExactly(CHAMGAGYEOK, ONLINE);
        assertThat(BasisSelector.select(Optional.of(CHAMGAGYEOK), Optional.empty(), Optional.of(RANGE)))
                .containsExactly(CHAMGAGYEOK);
        assertThat(BasisSelector.select(Optional.of(KAMIS), Optional.empty(), Optional.empty()))
                .containsExactly(KAMIS);
    }

    @Test
    @DisplayName("매장 가격이 없으면 온라인 가격만으로 판정한다")
    void onlineOnly() {
        // when, then
        assertThat(BasisSelector.select(Optional.empty(), Optional.of(ONLINE), Optional.of(RANGE)))
                .containsExactly(ONLINE);
    }

    @Test
    @DisplayName("판매글이 5개보다 적은 온라인 가격으로는 판정하지 않는다")
    void ignoresOnlineWithFewPosts() {
        // when, then
        assertThat(BasisSelector.select(Optional.of(CHAMGAGYEOK), Optional.of(FEW_ONLINE), Optional.of(RANGE)))
                .containsExactly(CHAMGAGYEOK);
        assertThat(BasisSelector.select(Optional.empty(), Optional.of(FEW_ONLINE), Optional.of(RANGE)))
                .containsExactly(RANGE);
    }

    @Test
    @DisplayName("비교할 기준가가 하나도 없을 때만 품목 범위를 쓰고, 그것도 없으면 근거가 없다")
    void fallsBackToItemRange() {
        // when, then
        assertThat(BasisSelector.select(Optional.empty(), Optional.empty(), Optional.of(RANGE)))
                .containsExactly(RANGE);
        assertThat(BasisSelector.select(Optional.empty(), Optional.empty(), Optional.empty()))
                .isEmpty();
    }

    private static ReferencePrice price(
            JudgmentSource source, SampleKind sampleKind, int sampleCount, boolean fewSamples) {
        return new ReferencePrice(
                source,
                BigDecimal.valueOf(900),
                new JudgeBand(BigDecimal.valueOf(5)),
                sampleKind,
                sampleCount,
                fewSamples,
                AS_OF);
    }
}
