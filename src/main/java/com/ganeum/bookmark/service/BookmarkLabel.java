package com.ganeum.bookmark.service;

import com.ganeum.catalog.SizeLabel;
import java.math.BigDecimal;

final class BookmarkLabel {

    private BookmarkLabel() {}

    static String ofItem(
            String itemName, String compareUnit, String compareLabel, BigDecimal amount, String unit, int quantity) {
        return itemName + " " + SizeLabel.of(amount, unit, compareUnit, compareLabel) + bundle(quantity);
    }

    static String ofProduct(String productName, int quantity) {
        return productName + bundle(quantity);
    }

    // 앱 unitSpec의 묶음 표기와 같아야 한다.
    private static String bundle(int quantity) {
        if (quantity == 1) {
            return "";
        }
        return " × " + quantity;
    }
}
