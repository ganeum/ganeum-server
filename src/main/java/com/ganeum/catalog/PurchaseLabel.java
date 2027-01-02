package com.ganeum.catalog;

import java.math.BigDecimal;

public final class PurchaseLabel {

    private PurchaseLabel() {}

    public static String ofItem(
            String itemName, String compareUnit, String compareLabel, BigDecimal amount, String unit, int quantity) {
        return itemName + " " + SizeLabel.of(amount, unit, compareUnit, compareLabel) + bundle(quantity);
    }

    public static String ofProduct(String productName, int quantity) {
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
