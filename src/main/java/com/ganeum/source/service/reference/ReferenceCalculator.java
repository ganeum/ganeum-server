package com.ganeum.source.service.reference;

import com.ganeum.catalog.ProductSource;
import com.ganeum.source.reference.ItemPrice;
import com.ganeum.source.reference.MeasuredBand.BandRule;
import com.ganeum.source.reference.MeasuredBand.PriceGap;
import com.ganeum.source.reference.ProductReference;
import com.ganeum.source.reference.ReferenceScope;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

interface ReferenceCalculator {

    ProductSource source();

    Optional<LocalDate> findEarliestDate();

    default ReferenceScope widen(ReferenceScope changed) {
        return changed;
    }

    List<ProductReference> calculateProducts(ReferenceScope scope);

    default List<ItemPrice> calculateItems(ReferenceScope scope) {
        return List.of();
    }

    BandRule bandRule();

    List<PriceGap> findPriceGaps(ReferenceScope recent);
}
