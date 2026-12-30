package com.ganeum.catalog.entity;

import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum ItemSource {
    KAMIS("\\d{3}-\\d{3,4}(-\\d{2})?"),
    CHAMGAGYEOK(".+"),
    ONLINE(".+"),
    KOSIS(".+");

    private final String codeFormat;

    public boolean isValidCode(String code) {
        return Pattern.matches(codeFormat, code);
    }
}
