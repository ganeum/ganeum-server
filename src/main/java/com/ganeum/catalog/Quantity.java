package com.ganeum.catalog;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Optional;
import java.util.Set;

public record Quantity(BigDecimal amount, AmountUnit unit) {

    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);
    private static final int UNIT_PRICE_SCALE = 2;
    private static final Set<AmountUnit> WEIGHT_AND_VOLUME = Set.of(AmountUnit.G, AmountUnit.ML);

    public static Quantity of(BigDecimal amount, String unitCode) {
        return switch (unitCode) {
            case "KG" -> new Quantity(amount.multiply(THOUSAND), AmountUnit.G);
            case "L" -> new Quantity(amount.multiply(THOUSAND), AmountUnit.ML);
            default -> new Quantity(amount, AmountUnit.valueOf(unitCode));
        };
    }

    public Quantity multiply(BigDecimal times) {
        return new Quantity(amount.multiply(times), unit);
    }

    public Optional<BigDecimal> unitPrice(BigDecimal price, Quantity compareBasis) {
        return exactUnitPrice(price, compareBasis)
                .map(unitPrice -> unitPrice.setScale(UNIT_PRICE_SCALE, RoundingMode.HALF_UP));
    }

    public Optional<BigDecimal> exactUnitPrice(BigDecimal price, Quantity compareBasis) {
        if (!isConvertibleTo(compareBasis.unit())) {
            return Optional.empty();
        }
        return Optional.of(price.multiply(compareBasis.amount()).divide(amount, MathContext.DECIMAL64));
    }

    private boolean isConvertibleTo(AmountUnit compareUnit) {
        return unit == compareUnit || (WEIGHT_AND_VOLUME.contains(unit) && WEIGHT_AND_VOLUME.contains(compareUnit));
    }
}
