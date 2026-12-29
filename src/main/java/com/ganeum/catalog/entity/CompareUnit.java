package com.ganeum.catalog.entity;

import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.EnumeratedValue;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

// code 값은 V2__catalog.sql의 CHECK와 같아야 한다.
@Getter
@RequiredArgsConstructor
public enum CompareUnit {
    GRAM("G"),
    KILOGRAM("KG"),
    MILLILITER("ML"),
    LITER("L"),
    EACH("EA"),
    METER("M");

    @JsonValue
    @EnumeratedValue
    private final String code;
}
