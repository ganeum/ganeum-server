package com.ganeum.bookmark.service;

import java.math.BigDecimal;
import java.util.regex.Pattern;

final class BookmarkLabel {

    private static final String EACH = "EA";
    private static final String DEFAULT_COUNT_WORD = "개";
    private static final Pattern LEADING_NUMBER = Pattern.compile("^[0-9.]+");

    private BookmarkLabel() {}

    static String ofItem(
            String itemName, String compareUnit, String compareLabel, BigDecimal amount, String unit, int quantity) {
        return itemName + " " + amount.stripTrailingZeros().toPlainString() + unitWord(compareUnit, compareLabel, unit)
                + bundle(quantity);
    }

    static String ofProduct(String productName, int quantity) {
        return productName + bundle(quantity);
    }

    private static String unitWord(String compareUnit, String compareLabel, String unit) {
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

    // 앱 unitSpec의 묶음 표기와 같아야 한다.
    private static String bundle(int quantity) {
        if (quantity == 1) {
            return "";
        }
        return " × " + quantity;
    }
}
