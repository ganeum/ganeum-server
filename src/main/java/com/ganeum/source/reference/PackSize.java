package com.ganeum.source.reference;

import com.ganeum.catalog.AmountUnit;
import com.ganeum.catalog.Quantity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

public record PackSize(Quantity total, int packCount, boolean packagedGoods) {

    // 한 개로 비교하는 상품은 무거워도 314g이다.
    private static final BigDecimal HEAVIEST_PIECE = BigDecimal.valueOf(500);

    public Optional<BigDecimal> unitPrice(BigDecimal price, Quantity compareBasis) {
        if (compareBasis.unit() == AmountUnit.EA && isCountedByPack()) {
            return new Quantity(BigDecimal.valueOf(packCount), AmountUnit.EA).unitPrice(price, compareBasis);
        }
        return total.unitPrice(price, compareBasis);
    }

    private boolean isCountedByPack() {
        BigDecimal pieceAmount = total.amount().divide(BigDecimal.valueOf(packCount), 2, RoundingMode.HALF_UP);
        return packagedGoods && total.unit() != AmountUnit.EA && pieceAmount.compareTo(HEAVIEST_PIECE) <= 0;
    }
}
