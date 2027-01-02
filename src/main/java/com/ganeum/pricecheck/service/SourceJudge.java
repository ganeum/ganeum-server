package com.ganeum.pricecheck.service;

import com.ganeum.pricecheck.dto.PriceCheckResponse.Judgment;
import com.ganeum.pricecheck.dto.PriceCheckResponse.Judgment.JudgmentBuilder;
import com.ganeum.pricecheck.dto.PriceCheckResponse.Range;
import com.ganeum.pricecheck.dto.PriceCheckResponse.Sample;
import com.ganeum.pricecheck.judgment.Basis;
import com.ganeum.pricecheck.judgment.Basis.ItemRange;
import com.ganeum.pricecheck.judgment.Basis.ReferencePrice;
import com.ganeum.pricecheck.judgment.JudgmentKind;
import com.ganeum.pricecheck.judgment.JudgmentText;
import com.ganeum.pricecheck.judgment.RangePosition;
import com.ganeum.pricecheck.judgment.Verdict;
import com.ganeum.pricecheck.judgment.VerdictCalculator;
import com.ganeum.pricecheck.judgment.VerdictCalculator.PriceVerdict;
import java.math.BigDecimal;

final class SourceJudge {

    private SourceJudge() {}

    static Judgment judge(BigDecimal userUnitPrice, Basis basis) {
        JudgmentBuilder judgment = Judgment.builder()
                .source(basis.source())
                .basisLabel(JudgmentText.basisLabel(basis.sampleKind(), basis.sampleCount()))
                .sample(Sample.of(basis.sampleKind(), basis.sampleCount()))
                .fewSamples(basis.fewSamples())
                .asOf(basis.asOf());
        return switch (basis) {
            case ReferencePrice price -> {
                PriceVerdict result = VerdictCalculator.calculate(userUnitPrice, price.unitPrice(), price.band());
                yield judgment.kind(JudgmentKind.FORMAL)
                        .verdict(result.verdict())
                        .diffPct(result.differencePercent())
                        .bandPct(price.band().percent())
                        .basisUnitPrice(Won.of(price.unitPrice()))
                        .build();
            }
            case ItemRange range ->
                judgment.kind(JudgmentKind.REFERENCE)
                        .verdict(Verdict.REFERENCE)
                        .range(new Range(Won.of(range.lowUnitPrice()), Won.of(range.highUnitPrice())))
                        .position(RangePosition.of(userUnitPrice, range))
                        .build();
        };
    }
}
