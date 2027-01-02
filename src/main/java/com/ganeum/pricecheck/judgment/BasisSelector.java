package com.ganeum.pricecheck.judgment;

import com.ganeum.pricecheck.judgment.Basis.ItemRange;
import com.ganeum.pricecheck.judgment.Basis.ReferencePrice;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public final class BasisSelector {

    private BasisSelector() {}

    public static List<Basis> select(
            Optional<ReferencePrice> store, Optional<ReferencePrice> online, Optional<ItemRange> itemRange) {
        List<Basis> prices = Stream.<Basis>concat(store.stream(), online.filter(price -> !price.fewSamples()).stream())
                .toList();
        if (!prices.isEmpty()) {
            return prices;
        }
        return itemRange.<List<Basis>>map(List::of).orElse(List.of());
    }
}
