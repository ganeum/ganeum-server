package com.ganeum.source.online;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.catalog.AmountUnit;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ItemCandidateTest {

    static final ItemCandidate RAMEN = ItemCandidate.of(115, "라면", "라면", List.of(), "EA", false);
    static final ItemCandidate CUP_RAMEN = ItemCandidate.of(154, "컵라면", "컵라면", List.of(), "EA", false);
    static final ItemCandidate COLA = ItemCandidate.of(179, "콜라", "콜라", List.of(), "ML", false);
    static final ItemCandidate SODA = ItemCandidate.of(168, "사이다", "사이다", List.of(), "ML", false);
    static final ItemCandidate POWDER = ItemCandidate.of(217, "세탁세제(가루형)", "가루세제", List.of("세제", "빨래세제"), "G", false);
    static final ItemCandidate LIQUID = ItemCandidate.of(218, "세탁세제(액체형)", "액체세제", List.of("세제", "빨래세제"), "ML", false);

    @Test
    @DisplayName("이름에 든 낱말로 품목을 고르고, 더 자세한 이름을 먼저 본다")
    void choosesByName() {
        assertThat(ItemCandidate.choose(List.of(RAMEN, CUP_RAMEN), "오뚜기열라면", AmountUnit.G))
                .contains(RAMEN);
        assertThat(ItemCandidate.choose(List.of(RAMEN, CUP_RAMEN), "오뚜기진라면컵라면", AmountUnit.G))
                .contains(CUP_RAMEN);
        assertThat(ItemCandidate.choose(List.of(RAMEN, CUP_RAMEN), "농심신라면큰사발면", AmountUnit.G))
                .contains(CUP_RAMEN);
    }

    @Test
    @DisplayName("이름이 같은 낱말로 겹치면 용량의 단위로 고른다")
    void choosesByUnit() {
        assertThat(ItemCandidate.choose(List.of(POWDER, LIQUID), "비트세탁세제", AmountUnit.G))
                .contains(POWDER);
        assertThat(ItemCandidate.choose(List.of(POWDER, LIQUID), "비트세탁세제", AmountUnit.ML))
                .contains(LIQUID);
    }

    @Test
    @DisplayName("서로 다른 품목 이름이 함께 있거나 아무 이름도 없으면 고르지 않는다")
    void doesNotChooseAmbiguousItem() {
        assertThat(ItemCandidate.choose(List.of(COLA, SODA), "스프라이트사이다탄산콜라환타", AmountUnit.ML))
                .isEmpty();
        assertThat(ItemCandidate.choose(List.of(COLA, SODA), "웰치스포도", AmountUnit.ML))
                .isEmpty();
    }
}
