package com.ganeum.source.service.reference;

import com.ganeum.catalog.ProductSource;
import com.ganeum.global.region.Region;
import com.ganeum.source.reference.BasisKind;
import com.ganeum.source.reference.PriceSummary;
import com.ganeum.source.reference.ProductReference;
import com.ganeum.source.reference.ProductReference.ReferenceKey;
import com.ganeum.source.reference.ReferenceScope;
import com.ganeum.source.reference.SampleKind;
import com.ganeum.source.repository.query.LinkedProductQueryRepository;
import com.ganeum.source.repository.query.LinkedProductQueryRepository.LinkedProduct;
import com.ganeum.source.repository.query.OnlineSampleQueryRepository;
import com.ganeum.source.repository.query.OnlineSampleQueryRepository.ListingPrice;
import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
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

    private static final int EARLIER_DAYS = 6;

    private final LinkedProductQueryRepository linkedProductQueryRepository;
    private final OnlineSampleQueryRepository onlineSampleQueryRepository;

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
    public List<ProductReference> calculateProducts(ReferenceScope scope) {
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
        return productsById.values().stream()
                .flatMap(links -> calculate(links, pricesByGroup, scope))
                .toList();
    }

    private Stream<ProductReference> calculate(
            List<LinkedProduct> links, Map<Long, List<ListingPrice>> pricesByGroup, ReferenceScope scope) {
        List<ListingPrice> prices = links.stream()
                .flatMap(link -> pricesByGroup.getOrDefault(groupIdOf(link), List.of()).stream())
                .toList();
        Collection<NavigableMap<LocalDate, BigDecimal>> listings = prices.stream()
                .collect(Collectors.groupingBy(
                        ListingPrice::listingId,
                        Collectors.toMap(
                                ListingPrice::priceDate,
                                OnlineReferenceCalculator::onePiecePrice,
                                (first, second) -> first,
                                () -> (NavigableMap<LocalDate, BigDecimal>) new TreeMap<LocalDate, BigDecimal>())))
                .values();
        LinkedProduct product = links.getFirst();
        return prices.stream()
                .map(ListingPrice::priceDate)
                .filter(priceDate -> !priceDate.isBefore(scope.from()))
                .collect(Collectors.toCollection(TreeSet::new))
                .stream()
                .map(asOf -> toReference(product, asOf, PriceSummary.medianOf(findLatestPrices(listings, asOf))));
    }

    private static List<BigDecimal> findLatestPrices(
            Collection<NavigableMap<LocalDate, BigDecimal>> listings, LocalDate asOf) {
        return listings.stream()
                .map(prices -> prices.subMap(asOf.minusDays(EARLIER_DAYS), true, asOf, true)
                        .lastEntry())
                .filter(Objects::nonNull)
                .map(Map.Entry::getValue)
                .toList();
    }

    private ProductReference toReference(LinkedProduct product, LocalDate asOf, PriceSummary onePiecePrices) {
        PriceSummary prices = onePiecePrices.multiply(product.packCount());
        return ProductReference.of(
                new ReferenceKey(product.id(), source(), Region.NATIONAL, asOf),
                BasisKind.MEDIAN,
                SampleKind.POSTS,
                prices,
                product.unitPrice(prices.value()).orElse(null));
    }

    private static BigDecimal onePiecePrice(ListingPrice price) {
        return BigDecimal.valueOf(price.salePrice())
                .divide(BigDecimal.valueOf(price.packCount()), MathContext.DECIMAL64);
    }

    private static Long groupIdOf(LinkedProduct link) {
        return Long.valueOf(link.code());
    }
}
