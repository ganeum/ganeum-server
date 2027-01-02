package com.ganeum.catalog;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

public record PackSize(Quantity total, int packCount, boolean packagedGoods) {

    // 한 개로 비교하는 상품은 무거워도 314g이다.
    private static final BigDecimal HEAVIEST_PIECE = BigDecimal.valueOf(500);

    public static Optional<PackSize> of(BigDecimal amount, String unitCode, int packCount, ProductSource judgeSource) {
        if (amount == null) {
            return Optional.empty();
        }
        return Optional.of(
                new PackSize(Quantity.of(amount, unitCode), packCount, judgeSource == ProductSource.CHAMGAGYEOK));
    }

    public Optional<BigDecimal> unitPrice(BigDecimal price, Quantity compareBasis) {
        return comparedQuantity(compareBasis).unitPrice(price, compareBasis);
    }

    public Optional<BigDecimal> exactUnitPrice(BigDecimal price, Quantity compareBasis) {
        return comparedQuantity(compareBasis).exactUnitPrice(price, compareBasis);
    }

    public Quantity pieces() {
        return new Quantity(BigDecimal.valueOf(packCount), AmountUnit.EA);
    }

    private Quantity comparedQuantity(Quantity compareBasis) {
        if (compareBasis.unit() == AmountUnit.EA && isCountedByPack()) {
            return pieces();
        }
        return total;
    }

    private boolean isCountedByPack() {
        BigDecimal pieceAmount = total.amount().divide(BigDecimal.valueOf(packCount), 2, RoundingMode.HALF_UP);
        boolean isWeightOrVolume = total.unit() == AmountUnit.G || total.unit() == AmountUnit.ML;
        return packagedGoods && isWeightOrVolume && pieceAmount.compareTo(HEAVIEST_PIECE) <= 0;
    }
}
