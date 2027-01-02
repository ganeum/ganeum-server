package com.ganeum.pricecheck.service;

import com.ganeum.pricecheck.dto.PriceCheckResponse.Judgment;
import com.ganeum.pricecheck.judgment.JudgmentKind;
import com.ganeum.pricecheck.judgment.JudgmentSource;
import com.ganeum.pricecheck.judgment.StorePrices;
import com.ganeum.pricecheck.judgment.StorePrices.PriceGroup;
import com.ganeum.pricecheck.repository.query.JudgeTargetQueryRepository.JudgedItem;
import com.ganeum.pricecheck.repository.query.JudgeTargetQueryRepository.JudgedProduct;
import com.ganeum.pricecheck.repository.query.StorePriceQueryRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class StorePriceFinder {

    private final StorePriceQueryRepository storePriceQueryRepository;

    Judgment addStorePrices(
            Judgment judgment, JudgedItem item, Optional<JudgedProduct> product, BigDecimal userUnitPrice) {
        if (judgment.source() != JudgmentSource.CHAMGAGYEOK || judgment.kind() != JudgmentKind.FORMAL) {
            return judgment;
        }
        return product.flatMap(
                        chosen -> StorePrices.compare(userUnitPrice, findPriceGroups(item, chosen, judgment.asOf())))
                .map(judgment::withStorePrices)
                .orElse(judgment);
    }

    private List<PriceGroup> findPriceGroups(JudgedItem item, JudgedProduct product, LocalDate surveyDate) {
        return product.packSize(item.judgeSource()).stream()
                .flatMap(size -> storePriceQueryRepository.countRegularPrices(product.id(), surveyDate).stream()
                        .flatMap(count -> size
                                .exactUnitPrice(BigDecimal.valueOf(count.price()), item.compareBasis())
                                .map(unitPrice -> new PriceGroup(count.price(), unitPrice, count.stores()))
                                .stream()))
                .toList();
    }
}
