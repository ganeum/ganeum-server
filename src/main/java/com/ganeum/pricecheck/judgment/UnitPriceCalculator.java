package com.ganeum.pricecheck.judgment;

import com.ganeum.catalog.PackSize;
import com.ganeum.catalog.ProductSource;
import com.ganeum.catalog.Quantity;
import java.math.BigDecimal;
import java.util.Optional;

public final class UnitPriceCalculator {

    private UnitPriceCalculator() {}

    public static Optional<BigDecimal> calculate(
            Purchase purchase, Optional<PackSize> product, Quantity compareBasis, ProductSource judgeSource) {
        return product.flatMap(packSize -> calculate(purchase, packSize, compareBasis))
                .or(() -> new PackSize(purchase.total(), purchase.quantity(), judgeSource == ProductSource.CHAMGAGYEOK)
                        .exactUnitPrice(purchase.totalPrice(), compareBasis));
    }

    private static Optional<BigDecimal> calculate(Purchase purchase, PackSize product, Quantity compareBasis) {
        return purchase.total()
                .exactUnitPrice(purchase.totalPrice(), product.total())
                .or(() -> purchase.total().exactUnitPrice(purchase.totalPrice(), product.pieces()))
                .flatMap(productPrice -> product.exactUnitPrice(productPrice, compareBasis));
    }
}
