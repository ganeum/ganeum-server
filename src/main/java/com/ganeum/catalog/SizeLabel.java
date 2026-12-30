package com.ganeum.catalog;

import java.math.BigDecimal;
import java.util.regex.Pattern;

public final class SizeLabel {

    private static final String EACH = "EA";
    private static final String DEFAULT_COUNT_WORD = "개";
    private static final Pattern LEADING_NUMBER = Pattern.compile("^[0-9.]+");

    private SizeLabel() {}

    public static String of(BigDecimal amount, String unit, String compareUnit, String compareLabel) {
        return amount.stripTrailingZeros().toPlainString() + unitWord(unit, compareUnit, compareLabel);
    }

    private static String unitWord(String unit, String compareUnit, String compareLabel) {
        return switch (unit) {
            case "G" -> "g";
            case "KG" -> "kg";
            case "ML" -> "ml";
            case "L" -> "L";
            case "M" -> "m";
            case EACH -> countWord(compareUnit, compareLabel);
            default -> throw new IllegalArgumentException("모르는 단위: " + unit);
        };
    }

    private static String countWord(String compareUnit, String compareLabel) {
        if (!EACH.equals(compareUnit)) {
            return DEFAULT_COUNT_WORD;
        }
        String word = LEADING_NUMBER.matcher(compareLabel).replaceFirst("");
        if (word.isEmpty()) {
            return DEFAULT_COUNT_WORD;
        }
        return word;
    }
}
