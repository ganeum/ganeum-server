package com.ganeum.catalog.entity;

import jakarta.persistence.EnumeratedValue;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

// DB(compare_unit)에는 code가 들어간다. code 값은 V2__catalog.sql의 CHECK와 같아야 한다.
@Getter
@RequiredArgsConstructor
public enum CompareUnit {
    GRAM("G"),
    KILOGRAM("KG"),
    MILLILITER("ML"),
    LITER("L"),
    EACH("EA"),
    METER("M");

    @EnumeratedValue
    private final String code;
}
