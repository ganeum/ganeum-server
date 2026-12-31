package com.ganeum.source.service.reference;

import com.ganeum.catalog.ProductSource;
import com.ganeum.catalog.Quantity;
import com.ganeum.source.reference.BasisKind;
import com.ganeum.source.reference.ItemPrice;
import com.ganeum.source.reference.MeasuredBand.BandRule;
import com.ganeum.source.reference.MeasuredBand.PriceGap;
import com.ganeum.source.reference.ProductReference;
import com.ganeum.source.reference.ProductReference.ReferenceKey;
import com.ganeum.source.reference.ReferenceScope;
import com.ganeum.source.reference.RegionAverage;
import com.ganeum.source.reference.RegionAverage.SurveySample;
import com.ganeum.source.reference.SurveyQuantity;
import com.ganeum.source.repository.query.KamisItemQueryRepository;
import com.ganeum.source.repository.query.KamisSampleQueryRepository;
import com.ganeum.source.repository.query.KamisSampleQueryRepository.SurveyPrice;
import com.ganeum.source.repository.query.LinkedProductQueryRepository;
import com.ganeum.source.repository.query.LinkedProductQueryRepository.LinkedProduct;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class KamisReferenceCalculator implements ReferenceCalculator {

    private static final String NO_GRADE = "-";

    private final LinkedProductQueryRepository linkedProductQueryRepository;
    private final KamisSampleQueryRepository kamisSampleQueryRepository;
    private final KamisItemQueryRepository kamisItemQueryRepository;
    private final KamisItemPriceCalculator kamisItemPriceCalculator;

    @Override
    public ProductSource source() {
        return ProductSource.KAMIS;
    }

    @Override
    public Optional<LocalDate> findEarliestDate() {
        return kamisSampleQueryRepository.findEarliestDate();
    }

    @Override
    public BandRule bandRule() {
        return new BandRule(28, 60);
    }

    @Override
    public List<ProductReference> calculateProducts(ReferenceScope scope) {
        return findSurveys(scope).stream().flatMap(this::calculate).toList();
    }

    @Override
    public List<ItemPrice> calculateItems(ReferenceScope scope) {
        return kamisItemPriceCalculator.calculate(
                kamisItemQueryRepository.findPricedByItem(scope), scope.from(), scope.to());
    }

    @Override
    public List<PriceGap> findPriceGaps(ReferenceScope recent) {
        Stream<PriceGap> productGaps = findSurveys(recent).stream()
                .flatMap(survey -> RegionAverage.findMarketGaps(survey.samples()).stream()
                        .map(gap -> new PriceGap(survey.product().itemId(), gap)));
        Stream<PriceGap> itemGaps =
                kamisItemPriceCalculator
                        .findPriceGaps(kamisItemQueryRepository.findPricedByItem(recent), recent.from(), recent.to())
                        .stream();
        return Stream.concat(productGaps, itemGaps).toList();
    }

    private List<ProductSurvey> findSurveys(ReferenceScope scope) {
        List<LinkedProduct> products = linkedProductQueryRepository.find(source(), scope);
        Set<String> kamisItemCodes =
                products.stream().map(product -> product.code().split("-")[1]).collect(Collectors.toSet());
        if (kamisItemCodes.isEmpty()) {
            return List.of();
        }
        Map<LinkKey, List<SurveyPrice>> pricesByLink =
                kamisSampleQueryRepository.findPrices(kamisItemCodes, scope.from(), scope.to()).stream()
                        .collect(Collectors.groupingBy(LinkKey::of));
        return products.stream().collect(Collectors.groupingBy(LinkedProduct::id)).values().stream()
                .flatMap(links -> findSurveys(links, pricesByLink))
                .toList();
    }

    private static Stream<ProductSurvey> findSurveys(
            List<LinkedProduct> links, Map<LinkKey, List<SurveyPrice>> pricesByLink) {
        return links.stream()
                .flatMap(link -> pricesByLink.getOrDefault(new LinkKey(link.code(), link.grade()), List.of()).stream())
                .collect(Collectors.groupingBy(SurveyPrice::surveyDate))
                .values()
                .stream()
                .map(prices -> new ProductSurvey(links.getFirst(), prices));
    }

    private Stream<ProductReference> calculate(ProductSurvey survey) {
        LinkedProduct product = survey.product();
        SurveyPrice surveyed = survey.prices().getFirst();
        Optional<Quantity> size = SurveyQuantity.of(surveyed.unitSize(), surveyed.unit());
        return RegionAverage.of(survey.samples()).stream()
                .map(average -> ProductReference.of(
                        new ReferenceKey(product.id(), source(), average.region(), surveyed.surveyDate()),
                        BasisKind.SURVEY_AVG,
                        average.sampleKind(),
                        average.prices(),
                        size.flatMap(packSize ->
                                        packSize.unitPrice(average.prices().value(), product.compareBasis()))
                                .orElse(null)));
    }

    private record ProductSurvey(LinkedProduct product, List<SurveyPrice> prices) {

        List<SurveySample> samples() {
            return prices.stream()
                    .map(price -> new SurveySample(
                            price.regionCode(), price.marketCode(), BigDecimal.valueOf(price.price()), false))
                    .toList();
        }
    }

    private record LinkKey(String code, String grade) {

        static LinkKey of(SurveyPrice price) {
            if (price.gradeName().equals(NO_GRADE)) {
                return new LinkKey(price.code(), "");
            }
            return new LinkKey(price.code(), price.gradeName());
        }
    }
}
