package com.ganeum.bookmark.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

// 범위는 bookmark_item의 DECIMAL(10,2), CHECK와 같아야 한다.
public record BookmarkSize(
        @NotNull @Positive @Digits(integer = 8, fraction = 2)
        BigDecimal amount,

        @NotNull @Pattern(regexp = "G|KG|ML|L|EA|M") String unit) {

    // stripTrailingZeros만 쓰면 30이 3E+1로 나간다.
    public static BookmarkSize of(BigDecimal amount, String unit) {
        return new BookmarkSize(new BigDecimal(amount.stripTrailingZeros().toPlainString()), unit);
    }
}
