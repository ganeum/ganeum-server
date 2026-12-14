package com.ganeum.bookmark.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class BookmarkLabelTest {

    @Test
    void countWordComesFromItemCompareLabel() {
        assertThat(BookmarkLabel.ofItem("계란", "EA", "30구", new BigDecimal("30.00"), "EA", 1))
                .isEqualTo("계란 30구");
        assertThat(BookmarkLabel.ofItem("고등어", "EA", "1마리", BigDecimal.valueOf(2), "EA", 1))
                .isEqualTo("고등어 2마리");
        assertThat(BookmarkLabel.ofItem("라면", "EA", "개", BigDecimal.valueOf(5), "EA", 1))
                .isEqualTo("라면 5개");
    }

    @Test
    void countOfItemComparedByWeightUsesDefaultCountWord() {
        assertThat(BookmarkLabel.ofItem("양파", "KG", "1kg", BigDecimal.valueOf(3), "EA", 1))
                .isEqualTo("양파 3개");
    }

    @Test
    void measuredSizeDropsTrailingZeros() {
        assertThat(BookmarkLabel.ofItem("쌀", "KG", "10kg", new BigDecimal("1.50"), "KG", 1))
                .isEqualTo("쌀 1.5kg");
        assertThat(BookmarkLabel.ofItem("돼지고기", "G", "100g", new BigDecimal("600.00"), "G", 1))
                .isEqualTo("돼지고기 600g");
        assertThat(BookmarkLabel.ofItem("콜라", "ML", "100ml", new BigDecimal("1.80"), "L", 1))
                .isEqualTo("콜라 1.8L");
        assertThat(BookmarkLabel.ofItem("랩", "M", "m", BigDecimal.valueOf(30), "M", 1))
                .isEqualTo("랩 30m");
    }

    @Test
    void bundleOfTwoOrMoreIsAppended() {
        assertThat(BookmarkLabel.ofItem("계란", "EA", "30구", BigDecimal.valueOf(30), "EA", 2))
                .isEqualTo("계란 30구 × 2");
        assertThat(BookmarkLabel.ofProduct("신라면(5개입)", 1)).isEqualTo("신라면(5개입)");
        assertThat(BookmarkLabel.ofProduct("신라면(5개입)", 3)).isEqualTo("신라면(5개입) × 3");
    }
}
