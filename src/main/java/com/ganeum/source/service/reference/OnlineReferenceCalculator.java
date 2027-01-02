package com.ganeum.source.service.reference;

import com.ganeum.catalog.ProductSource;
import com.ganeum.global.region.Region;
import com.ganeum.source.reference.BasisKind;
import com.ganeum.source.reference.MeasuredBand.BandRule;
import com.ganeum.source.reference.MeasuredBand.PriceGap;
import com.ganeum.source.reference.PlausiblePrice;
import com.ganeum.source.reference.PriceSummary;
import com.ganeum.source.reference.ProductReference;
import com.ganeum.source.reference.ProductReference.ReferenceKey;
import com.ganeum.source.reference.ReferenceScope;
import com.ganeum.source.reference.SampleKind;
import com.ganeum.source.repository.query.LinkedProductQueryRepository;
import com.ganeum.source.repository.query.LinkedProductQueryRepository.LinkedProduct;
import com.ganeum.source.repository.query.OnlineSampleQueryRepository;
import com.ganeum.source.repository.query.OnlineSampleQueryRepository.ListingPrice;
import com.ganeum.source.repository.query.StoreReferenceQueryRepository;
import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.NavigableSet;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class OnlineReferenceCalculator implements ReferenceCalculator {

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");
    private static final int EARLIER_DAYS = 6;

    private final LinkedProductQueryRepository linkedProductQueryRepository;
    private final OnlineSampleQueryRepository onlineSampleQueryRepository;
    private final StoreReferenceQueryRepository storeReferenceQueryRepository;
    private final Clock clock;

    @Override
    public ProductSource source() {
        return ProductSource.ONLINE;
    }

    @Override
    public Optional<LocalDate> findEarliestDate() {
        return onlineSampleQueryRepository.findEarliestDate();
    }

    @Override
    public ReferenceScope widen(ReferenceScope changed) {
        return changed.widen(changed.from(), changed.to().plusDays(EARLIER_DAYS));
    }

    @Override
    public BandRule bandRule() {
        return new BandRule(30, 10);
    }

    @Override
    public List<ProductReference> calculateProducts(ReferenceScope scope) {
        return findListings(scope).stream()
                .flatMap(listings -> listings.findPriceDates(scope.from()).stream()
                        .flatMap(asOf -> findReference(listings, asOf).stream()))
                .toList();
    }

    @Override
    public List<PriceGap> findPriceGaps(ReferenceScope recent) {
        return findListings(recent).stream()
                .flatMap(listings -> listings.findPriceDates(recent.from()).reversed().stream()
                        .limit(1)
                        .flatMap(latestDate ->
                                findPriceGaps(listings.product().itemId(), listings.findPricesAt(latestDate))))
                .toList();
    }

    private static Stream<PriceGap> findPriceGaps(long itemId, List<BigDecimal> onePiecePrices) {
        if (SampleKind.POSTS.isFew(onePiecePrices.size())) {
            return Stream.empty();
        }
        PriceSummary median = PriceSummary.medianOf(onePiecePrices);
        return onePiecePrices.stream().map(price -> new PriceGap(itemId, median.gapPercentOf(price)));
    }

    private List<ProductListings> findListings(ReferenceScope scope) {
        Map<Long, List<LinkedProduct>> productsById = linkedProductQueryRepository.find(source(), scope).stream()
                .collect(Collectors.groupingBy(LinkedProduct::id));
        if (productsById.isEmpty()) {
            return List.of();
        }
        List<Long> groupIds = productsById.values().stream()
                .flatMap(List::stream)
                .map(OnlineReferenceCalculator::groupIdOf)
                .distinct()
                .toList();
        Map<Long, List<ListingPrice>> pricesByGroup =
                onlineSampleQueryRepository
                        .findPrices(groupIds, scope.from().minusDays(EARLIER_DAYS), scope.to())
                        .stream()
                        .collect(Collectors.groupingBy(ListingPrice::groupId));
        LocalDate today = LocalDate.now(clock.withZone(KOREA));
        Map<Long, Integer> storePrices = storeReferenceQueryRepository.findLatestPrices(
                productsById.keySet(), ProductSource.CHAMGAGYEOK.findOldestUsableDate(today));
        return productsById.values().stream()
                .map(links -> toListings(links, pricesByGroup, storePrices))
                .toList();
    }

    private static ProductListings toListings(
            List<LinkedProduct> links, Map<Long, List<ListingPrice>> pricesByGroup, Map<Long, Integer> storePrices) {
        LinkedProduct product = links.getFirst();
        Optional<BigDecimal> storePrice = Optional.ofNullable(storePrices.get(product.id()))
                .map(packPrice -> onePiecePrice(packPrice, product.packCount()));
        Map<Long, NavigableMap<LocalDate, BigDecimal>> pricesByListing = new HashMap<>();
        links.stream()
                .flatMap(link -> pricesByGroup.getOrDefault(groupIdOf(link), List.of()).stream())
                .forEach(listing -> pricesByListing
                        .computeIfAbsent(listing.listingId(), listingId -> new TreeMap<>())
                        .put(listing.priceDate(), onePiecePrice(listing.salePrice(), listing.packCount())));
        return new ProductListings(product, storePrice, pricesByListing.values());
    }

    private Optional<ProductReference> findReference(ProductListings listings, LocalDate asOf) {
        List<BigDecimal> onePiecePrices = listings.findPricesAt(asOf);
        if (onePiecePrices.isEmpty()) {
            return Optional.empty();
        }
        LinkedProduct product = listings.product();
        PriceSummary prices = PriceSummary.medianOf(onePiecePrices).multiply(product.packCount());
        return Optional.of(ProductReference.of(
                new ReferenceKey(product.id(), source(), Region.NATIONAL, asOf),
                BasisKind.MEDIAN,
                SampleKind.POSTS,
                prices,
                product.unitPrice(prices.value()).orElse(null)));
    }

    private static BigDecimal onePiecePrice(int packPrice, int packCount) {
        return BigDecimal.valueOf(packPrice).divide(BigDecimal.valueOf(packCount), MathContext.DECIMAL64);
    }

    private static Long groupIdOf(LinkedProduct link) {
        return Long.valueOf(link.code());
    }

    private record ProductListings(
            LinkedProduct product,
            Optional<BigDecimal> storePrice,
            Collection<NavigableMap<LocalDate, BigDecimal>> onePiecePrices) {

        NavigableSet<LocalDate> findPriceDates(LocalDate from) {
            return onePiecePrices.stream()
                    .flatMap(prices -> prices.tailMap(from, true).keySet().stream())
                    .collect(Collectors.toCollection(TreeSet::new));
        }

        List<BigDecimal> findPricesAt(LocalDate asOf) {
            return onePiecePrices.stream()
                    .map(prices -> prices.subMap(asOf.minusDays(EARLIER_DAYS), true, asOf, true)
                            .lastEntry())
                    .filter(Objects::nonNull)
                    .map(Map.Entry::getValue)
                    .filter(this::isPlausible)
                    .toList();
        }

        private boolean isPlausible(BigDecimal onlinePrice) {
            return storePrice.isEmpty() || PlausiblePrice.isPlausible(onlinePrice, storePrice.get());
        }
    }
}
