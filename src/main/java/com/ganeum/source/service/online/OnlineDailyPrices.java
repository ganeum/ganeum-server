package com.ganeum.source.service.online;

import com.ganeum.source.repository.bulk.OnlinePriceBulkRepository.ListingPrice;
import com.ganeum.source.service.online.OnlineRawFile.OnlinePrice;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** 같은 판매글의 가격이 갈리면 온 순서와 상관없이 결과가 같도록 낮은 가격을 쓴다. */
class OnlineDailyPrices {

    private static final Comparator<ListingPrice> CHEAPEST =
            Comparator.comparingInt(ListingPrice::salePrice).thenComparingInt(ListingPrice::discountPrice);

    private final Map<ListingKey, ListingPrice> prices = new HashMap<>();

    void add(OnlinePrice price) {
        ListingPrice listingPrice = new ListingPrice(
                price.pi(),
                price.name(),
                Math.toIntExact(price.salePrice()),
                Math.toIntExact(price.discountPrice()),
                List.of(price.itemCode()));
        prices.merge(new ListingKey(price.pi(), price.name()), listingPrice, OnlineDailyPrices::combine);
    }

    List<ListingPrice> sorted() {
        return prices.values().stream()
                .sorted(Comparator.comparingLong(ListingPrice::pi).thenComparing(ListingPrice::name))
                .toList();
    }

    private static ListingPrice combine(ListingPrice first, ListingPrice second) {
        ListingPrice cheapest = first;
        if (CHEAPEST.compare(second, first) < 0) {
            cheapest = second;
        }
        List<String> itemCodes = Stream.of(first.itemCodes(), second.itemCodes())
                .flatMap(Collection::stream)
                .distinct()
                .sorted()
                .toList();
        return new ListingPrice(
                cheapest.pi(), cheapest.name(), cheapest.salePrice(), cheapest.discountPrice(), itemCodes);
    }

    private record ListingKey(long pi, String name) {}
}
