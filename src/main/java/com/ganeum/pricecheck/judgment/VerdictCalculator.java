package com.ganeum.pricecheck.judgment;

import com.ganeum.catalog.JudgeBand;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

public final class VerdictCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private VerdictCalculator() {}

    public static PriceVerdict calculate(BigDecimal userUnitPrice, BigDecimal basisUnitPrice, JudgeBand band) {
        BigDecimal differencePercent = findDifferencePercent(userUnitPrice, basisUnitPrice);
        return new PriceVerdict(findVerdict(differencePercent, band), differencePercent);
    }

    private static Verdict findVerdict(BigDecimal differencePercent, JudgeBand band) {
        if (differencePercent.abs().compareTo(band.percent()) < 0) {
            return Verdict.NORMAL;
        }
        if (differencePercent.signum() < 0) {
            return Verdict.CHEAP;
        }
        return Verdict.EXPENSIVE;
    }

    // 정확히 5%인 값도 나누면 4.9999…%가 되므로, 버리기 전에 넷째 자리로 맞춘다.
    private static BigDecimal findDifferencePercent(BigDecimal userUnitPrice, BigDecimal basisUnitPrice) {
        return userUnitPrice
                .subtract(basisUnitPrice)
                .multiply(HUNDRED)
                .divide(basisUnitPrice, MathContext.DECIMAL64)
                .setScale(4, RoundingMode.HALF_UP)
                .setScale(1, RoundingMode.DOWN);
    }

    public record PriceVerdict(Verdict verdict, BigDecimal differencePercent) {}
}
