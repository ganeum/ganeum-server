package com.ganeum.pricecheck.service;

import com.ganeum.catalog.JudgeBands;
import com.ganeum.catalog.ProductSource;
import com.ganeum.pricecheck.judgment.Basis;
import com.ganeum.pricecheck.judgment.Basis.ItemRange;
import com.ganeum.pricecheck.judgment.Basis.ReferencePrice;
import com.ganeum.pricecheck.judgment.BasisSelector;
import com.ganeum.pricecheck.judgment.JudgmentSource;
import com.ganeum.pricecheck.judgment.LikelyProducts.PricedProduct;
import com.ganeum.pricecheck.repository.query.BasisQueryRepository;
import com.ganeum.pricecheck.repository.query.BasisQueryRepository.StoredReference;
import com.ganeum.pricecheck.repository.query.JudgeTargetQueryRepository.JudgedItem;
import com.ganeum.pricecheck.repository.query.JudgeTargetQueryRepository.JudgedProduct;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class BasisFinder {

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final BasisQueryRepository basisQueryRepository;
    private final JudgeBands judgeBands;
    private final Clock clock;

    List<Basis> find(JudgedItem item, Optional<JudgedProduct> product) {
        Optional<ReferencePrice> storePrice = product.flatMap(chosen -> findPrice(item, chosen, item.judgeSource()))
                .or(() -> findItemPrice(item));
        Optional<ReferencePrice> onlinePrice = product.flatMap(chosen -> findPrice(item, chosen, ProductSource.ONLINE));
        return BasisSelector.select(storePrice, onlinePrice, findItemRange(item));
    }

    List<PricedProduct> findProductsInRange(JudgedItem item, ItemRange range) {
        return basisQueryRepository.findProductsInRange(item.id(), range);
    }

    private Optional<ReferencePrice> findPrice(JudgedItem item, JudgedProduct product, ProductSource source) {
        return basisQueryRepository
                .findProductReference(product.id(), source, oldestUsableDate(source))
                .flatMap(reference -> findUnroundedUnitPrice(item, product, reference)
                        .map(unitPrice -> new ReferencePrice(
                                JudgmentSource.valueOf(source.name()),
                                unitPrice,
                                judgeBands.find(item.id(), source),
                                reference.sampleKind(),
                                reference.sampleCount(),
                                reference.fewSamples(),
                                reference.asOf())));
    }

    private static Optional<BigDecimal> findUnroundedUnitPrice(
            JudgedItem item, JudgedProduct product, StoredReference reference) {
        Optional<BigDecimal> savedUnitPrice = Optional.ofNullable(reference.unitPrice());
        return savedUnitPrice
                .flatMap(saved -> product.packSize(item.judgeSource())
                        .flatMap(
                                size -> size.exactUnitPrice(BigDecimal.valueOf(reference.price()), item.compareBasis()))
                        .filter(exact -> exact.setScale(saved.scale(), RoundingMode.HALF_UP)
                                        .compareTo(saved)
                                == 0))
                .or(() -> savedUnitPrice);
    }

    private Optional<ReferencePrice> findItemPrice(JudgedItem item) {
        ProductSource source = item.judgeSource();
        return basisQueryRepository
                .findItemPrice(item.id(), source, oldestUsableDate(source))
                .map(price -> new ReferencePrice(
                        JudgmentSource.valueOf(source.name()),
                        price.unitPrice(),
                        judgeBands.find(item.id(), source),
                        price.sampleKind(),
                        price.sampleCount(),
                        false,
                        price.asOf()));
    }

    private Optional<ItemRange> findItemRange(JudgedItem item) {
        return findItemRange(item, item.judgeSource()).or(() -> findItemRange(item, ProductSource.ONLINE));
    }

    private Optional<ItemRange> findItemRange(JudgedItem item, ProductSource source) {
        return basisQueryRepository.findItemRange(item.id(), source, oldestUsableDate(source));
    }

    private LocalDate oldestUsableDate(ProductSource source) {
        return source.findOldestUsableDate(LocalDate.now(clock.withZone(KOREA)));
    }
}
