package com.ganeum.bookmark.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class BookmarkLabelTest {

    @Test
    void countWordComesFromItemCompareLabel() {
        // when
        String eggLabel = BookmarkLabel.ofItem("계란", "EA", "30구", new BigDecimal("30.00"), "EA", 1);
        String mackerelLabel = BookmarkLabel.ofItem("고등어", "EA", "1마리", BigDecimal.valueOf(2), "EA", 1);
        String ramenLabel = BookmarkLabel.ofItem("라면", "EA", "개", BigDecimal.valueOf(5), "EA", 1);

        // then
        assertThat(eggLabel).isEqualTo("계란 30구");
        assertThat(mackerelLabel).isEqualTo("고등어 2마리");
        assertThat(ramenLabel).isEqualTo("라면 5개");
    }

    @Test
    void countOfItemComparedByWeightUsesDefaultCountWord() {
        // when
        String onionLabel = BookmarkLabel.ofItem("양파", "KG", "1kg", BigDecimal.valueOf(3), "EA", 1);

        // then
        assertThat(onionLabel).isEqualTo("양파 3개");
    }

    @Test
    void measuredSizeDropsTrailingZeros() {
        // when
        String riceLabel = BookmarkLabel.ofItem("쌀", "KG", "10kg", new BigDecimal("1.50"), "KG", 1);
        String porkLabel = BookmarkLabel.ofItem("돼지고기", "G", "100g", new BigDecimal("600.00"), "G", 1);
        String colaLabel = BookmarkLabel.ofItem("콜라", "ML", "100ml", new BigDecimal("1.80"), "L", 1);
        String wrapLabel = BookmarkLabel.ofItem("랩", "M", "m", BigDecimal.valueOf(30), "M", 1);

        // then
        assertThat(riceLabel).isEqualTo("쌀 1.5kg");
        assertThat(porkLabel).isEqualTo("돼지고기 600g");
        assertThat(colaLabel).isEqualTo("콜라 1.8L");
        assertThat(wrapLabel).isEqualTo("랩 30m");
    }

    @Test
    void bundleOfTwoOrMoreIsAppended() {
        // when
        String twoEggTrays = BookmarkLabel.ofItem("계란", "EA", "30구", BigDecimal.valueOf(30), "EA", 2);
        String oneRamenPack = BookmarkLabel.ofProduct("신라면(5개입)", 1);
        String threeRamenPacks = BookmarkLabel.ofProduct("신라면(5개입)", 3);

        // then
        assertThat(twoEggTrays).isEqualTo("계란 30구 × 2");
        assertThat(oneRamenPack).isEqualTo("신라면(5개입)");
        assertThat(threeRamenPacks).isEqualTo("신라면(5개입) × 3");
    }
}
