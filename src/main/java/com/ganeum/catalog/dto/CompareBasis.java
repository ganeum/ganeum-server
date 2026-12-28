package com.ganeum.catalog.dto;

import com.ganeum.catalog.entity.CompareUnit;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** 범위는 item의 DECIMAL(10,2)와 같아야 한다. */
public record CompareBasis(
        @NotNull @Positive @Digits(integer = 8, fraction = 2)
        BigDecimal amount,

        @NotNull CompareUnit unit,
        @NotBlank @Size(max = 20) String label) {

    public CompareBasis {
        label = RequestText.strip(label);
    }
}
