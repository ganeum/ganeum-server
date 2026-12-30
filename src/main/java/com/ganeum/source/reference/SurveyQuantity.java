package com.ganeum.source.reference;

import com.ganeum.catalog.AmountUnit;
import com.ganeum.catalog.Quantity;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

public final class SurveyQuantity {

    private static final Map<String, Quantity> UNITS = Map.ofEntries(
            Map.entry("g", one(AmountUnit.G)),
            Map.entry("kg", one(AmountUnit.G).multiply(BigDecimal.valueOf(1000))),
            Map.entry("ml", one(AmountUnit.ML)),
            Map.entry("L", one(AmountUnit.ML).multiply(BigDecimal.valueOf(1000))),
            Map.entry("개", one(AmountUnit.EA)),
            Map.entry("구", one(AmountUnit.EA)),
            Map.entry("마리", one(AmountUnit.EA)),
            Map.entry("장", one(AmountUnit.EA)),
            Map.entry("포기", one(AmountUnit.EA)),
            Map.entry("손", one(AmountUnit.EA).multiply(BigDecimal.TWO)));

    private SurveyQuantity() {}

    public static Optional<Quantity> of(BigDecimal unitSize, String unitName) {
        return Optional.ofNullable(UNITS.get(unitName)).map(unit -> unit.multiply(unitSize));
    }

    private static Quantity one(AmountUnit unit) {
        return new Quantity(BigDecimal.ONE, unit);
    }
}
