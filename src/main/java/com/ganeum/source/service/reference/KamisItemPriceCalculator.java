package com.ganeum.source.service.reference;

import com.ganeum.catalog.Quantity;
import com.ganeum.source.reference.ItemPrice;
import com.ganeum.source.reference.MeasuredBand.PriceGap;
import com.ganeum.source.reference.RegionAverage;
import com.ganeum.source.reference.RegionAverage.SurveySample;
import com.ganeum.source.reference.SurveyQuantity;
import com.ganeum.source.repository.query.KamisItemQueryRepository.KamisItemLink;
import com.ganeum.source.repository.query.KamisSampleQueryRepository;
import com.ganeum.source.repository.query.KamisSampleQueryRepository.SurveyPrice;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class KamisItemPriceCalculator {

    private static final String LOWER_GRADE = "중품";

    private final KamisSampleQueryRepository kamisSampleQueryRepository;

    List<ItemPrice> calculate(List<KamisItemLink> links, LocalDate from, LocalDate to) {
        return findSamples(links, from, to).entrySet().stream()
                .flatMap(entry -> RegionAverage.of(entry.getValue()).stream()
                        .map(average -> ItemPrice.of(
                                entry.getKey().itemId(), entry.getKey().surveyDate(), average)))
                .toList();
    }

    List<PriceGap> findPriceGaps(List<KamisItemLink> links, LocalDate from, LocalDate to) {
        return findSamples(links, from, to).entrySet().stream()
                .flatMap(entry -> RegionAverage.findMarketGaps(entry.getValue()).stream()
                        .map(gap -> new PriceGap(entry.getKey().itemId(), gap)))
                .toList();
    }

    private Map<ItemDate, List<SurveySample>> findSamples(List<KamisItemLink> links, LocalDate from, LocalDate to) {
        if (links.isEmpty()) {
            return Map.of();
        }
        Map<String, List<KamisItemLink>> linksByCode =
                links.stream().collect(Collectors.groupingBy(KamisItemLink::code));
        Set<String> kamisItemCodes =
                linksByCode.keySet().stream().map(code -> code.split("-")[1]).collect(Collectors.toSet());
        Map<ItemDate, List<SurveySample>> samples = new HashMap<>();
        for (SurveyPrice price : kamisSampleQueryRepository.findPrices(kamisItemCodes, from, to)) {
            findLinks(linksByCode, price)
                    .forEach(link -> toSample(link, price)
                            .ifPresent(sample -> samples.computeIfAbsent(
                                            new ItemDate(link.itemId(), price.surveyDate()), key -> new ArrayList<>())
                                    .add(sample)));
        }
        return samples;
    }

    private static Stream<KamisItemLink> findLinks(Map<String, List<KamisItemLink>> linksByCode, SurveyPrice price) {
        String wholeItemCode = price.categoryCode() + "-" + price.itemCode();
        return Stream.of(wholeItemCode, price.code())
                .flatMap(code -> linksByCode.getOrDefault(code, List.of()).stream())
                .filter(link -> !isExcluded(link, price));
    }

    private static boolean isExcluded(KamisItemLink link, SurveyPrice price) {
        String excludedVarieties = Objects.requireNonNullElse(link.excludedVarieties(), "");
        return Arrays.asList(excludedVarieties.split(";")).contains(price.varietyName());
    }

    private static Optional<SurveySample> toSample(KamisItemLink link, SurveyPrice price) {
        return SurveyQuantity.of(price.unitSize(), price.unit())
                .flatMap(surveyed -> surveyed.unitPrice(
                        BigDecimal.valueOf(price.price()), Quantity.of(link.compareAmount(), link.compareUnit())))
                .map(unitPrice -> new SurveySample(
                        price.regionCode(),
                        price.marketCode(),
                        unitPrice,
                        price.gradeName().equals(LOWER_GRADE)));
    }

    private record ItemDate(long itemId, LocalDate surveyDate) {}
}
