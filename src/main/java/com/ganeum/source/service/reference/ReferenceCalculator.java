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

    /** 표본이 한두 개면 기준가가 그 값과 같아져 폭이 좁게 나오므로, 표본이 적은 상품은 뺀다. */
    List<PriceGap> findPriceGaps(ReferenceScope recent);
}
