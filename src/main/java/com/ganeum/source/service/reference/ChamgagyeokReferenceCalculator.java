package com.ganeum.source.service.reference;

import com.ganeum.catalog.ProductSource;
import com.ganeum.global.region.Region;
import com.ganeum.source.reference.BasisKind;
import com.ganeum.source.reference.MeasuredBand.BandRule;
import com.ganeum.source.reference.MeasuredBand.PriceGap;
import com.ganeum.source.reference.PriceSummary;
import com.ganeum.source.reference.ProductReference;
import com.ganeum.source.reference.ProductReference.ReferenceKey;
import com.ganeum.source.reference.ReferenceScope;
import com.ganeum.source.reference.SampleKind;
import com.ganeum.source.reference.SurveyCompleteness;
import com.ganeum.source.repository.query.ChamgagyeokSampleQueryRepository;
import com.ganeum.source.repository.query.ChamgagyeokSampleQueryRepository.StorePrice;
import com.ganeum.source.repository.query.LinkedProductQueryRepository;
import com.ganeum.source.repository.query.LinkedProductQueryRepository.LinkedProduct;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class ChamgagyeokReferenceCalculator implements ReferenceCalculator {

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final LinkedProductQueryRepository linkedProductQueryRepository;
    private final ChamgagyeokSampleQueryRepository chamgagyeokSampleQueryRepository;
    private final Clock clock;

    @Override
    public ProductSource source() {
        return ProductSource.CHAMGAGYEOK;
    }

    @Override
    public Optional<LocalDate> findEarliestDate() {
        return chamgagyeokSampleQueryRepository.findEarliestDate();
    }

    @Override
    public ReferenceScope widen(ReferenceScope changed) {
        LocalDate today = today();
        return changed.widen(today.minusDays(SurveyCompleteness.RECHECK_DAYS), today);
    }

    @Override
    public BandRule bandRule() {
        return new BandRule(90, 60);
    }

    @Override
    public List<ProductReference> calculateProducts(ReferenceScope scope) {
        List<LinkedProduct> products = linkedProductQueryRepository.find(source(), scope);
        Map<Long, LinkedProduct> productsById = products.stream()
                .collect(Collectors.toMap(LinkedProduct::id, product -> product, (first, second) -> first));
        return findPrices(products, findCompleteDates(scope)).entrySet().stream()
                .map(entry -> toReference(
                        entry.getKey(),
                        PriceSummary.medianOf(entry.getValue()),
                        productsById.get(entry.getKey().productId())))
                .toList();
    }

    @Override
    public List<PriceGap> findPriceGaps(ReferenceScope recent) {
        List<LinkedProduct> products = linkedProductQueryRepository.find(source(), recent);
        Map<Long, Long> itemIds = products.stream()
                .collect(Collectors.toMap(LinkedProduct::id, LinkedProduct::itemId, (first, second) -> first));
        return findPrices(products, findCompleteDates(recent)).entrySet().stream()
                .filter(entry -> entry.getKey().region() == Region.NATIONAL)
                .filter(entry -> !SampleKind.STORES.isFew(entry.getValue().size()))
                .flatMap(entry -> {
                    PriceSummary median = PriceSummary.medianOf(entry.getValue());
                    long itemId = itemIds.get(entry.getKey().productId());
                    return entry.getValue().stream().map(price -> new PriceGap(itemId, median.gapPercentOf(price)));
                })
                .toList();
    }

    private Map<ReferenceKey, List<BigDecimal>> findPrices(List<LinkedProduct> products, Set<LocalDate> surveyDates) {
        Map<ReferenceKey, List<BigDecimal>> prices = new HashMap<>();
        if (surveyDates.isEmpty() || products.isEmpty()) {
            return prices;
        }
        Map<Long, List<LinkedProduct>> productsByGoodId =
                products.stream().collect(Collectors.groupingBy(product -> Long.valueOf(product.code())));
        for (StorePrice storePrice :
                chamgagyeokSampleQueryRepository.findRegularPrices(surveyDates, productsByGoodId.keySet())) {
            for (LinkedProduct product : productsByGoodId.get(storePrice.goodId())) {
                regionsOf(storePrice)
                        .forEach(region -> prices.computeIfAbsent(
                                        new ReferenceKey(product.id(), source(), region, storePrice.surveyDate()),
                                        key -> new ArrayList<>())
                                .add(BigDecimal.valueOf(storePrice.price())));
            }
        }
        return prices;
    }

    private Set<LocalDate> findCompleteDates(ReferenceScope scope) {
        Map<LocalDate, Integer> storeCounts = chamgagyeokSampleQueryRepository.countStores(
                scope.from().minusDays(SurveyCompleteness.COMPARED_DAYS), scope.to());
        return SurveyCompleteness.findCompleteDates(storeCounts, today()).stream()
                .filter(surveyDate -> !surveyDate.isBefore(scope.from()))
                .collect(Collectors.toSet());
    }

    private static List<Region> regionsOf(StorePrice storePrice) {
        return Region.ofCode(storePrice.sidoCode())
                .map(sido -> List.of(Region.NATIONAL, sido))
                .orElse(List.of(Region.NATIONAL));
    }

    private static ProductReference toReference(ReferenceKey key, PriceSummary prices, LinkedProduct product) {
        return ProductReference.of(
                key,
                BasisKind.MEDIAN,
                SampleKind.STORES,
                prices,
                product.unitPrice(prices.value()).orElse(null));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(KOREA));
    }
}
