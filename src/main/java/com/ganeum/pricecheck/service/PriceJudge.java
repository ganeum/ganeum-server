package com.ganeum.pricecheck.service;

import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import com.ganeum.global.error.InvalidFieldException;
import com.ganeum.pricecheck.dto.NotFoundReason;
import com.ganeum.pricecheck.dto.PriceCheckRequest;
import com.ganeum.pricecheck.dto.PriceCheckResponse;
import com.ganeum.pricecheck.dto.PriceCheckResponse.Input;
import com.ganeum.pricecheck.dto.PriceCheckResponse.Item;
import com.ganeum.pricecheck.dto.PriceCheckResponse.Judgment;
import com.ganeum.pricecheck.dto.PriceCheckResponse.PriceCheckResponseBuilder;
import com.ganeum.pricecheck.dto.PriceCheckResponse.Product;
import com.ganeum.pricecheck.dto.PriceCheckResponse.Sample;
import com.ganeum.pricecheck.dto.PriceCheckResponse.Unit;
import com.ganeum.pricecheck.entity.PriceCheckStatus;
import com.ganeum.pricecheck.judgment.Basis.ReferencePrice;
import com.ganeum.pricecheck.judgment.JudgmentKind;
import com.ganeum.pricecheck.judgment.JudgmentText;
import com.ganeum.pricecheck.judgment.UnitPriceCalculator;
import com.ganeum.pricecheck.judgment.VerdictCalculator;
import com.ganeum.pricecheck.judgment.VerdictCalculator.PriceVerdict;
import com.ganeum.pricecheck.repository.query.JudgeTargetQueryRepository;
import com.ganeum.pricecheck.repository.query.JudgeTargetQueryRepository.JudgedItem;
import com.ganeum.pricecheck.repository.query.JudgeTargetQueryRepository.JudgedProduct;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class PriceJudge {

    // price_check.user_unit_price가 DECIMAL(12,2)다.
    private static final BigDecimal HIGHEST_UNIT_PRICE = BigDecimal.valueOf(1_000_000_000);

    private final JudgeTargetQueryRepository judgeTargetQueryRepository;
    private final BasisFinder basisFinder;
    private final Clock clock;

    JudgedPrice judge(PriceCheckRequest request) {
        JudgedItem item = judgeTargetQueryRepository
                .findItem(request.itemId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        Optional<JudgedProduct> product = findProduct(request);
        BigDecimal userUnitPrice = calculateUnitPrice(request, item, product);
        PriceCheckResponseBuilder response = PriceCheckResponse.builder()
                .item(new Item(item.id(), item.name(), item.iconKey()))
                .product(product.map(PriceJudge::toProduct).orElse(null))
                .input(new Input(request.price(), request.priceLabel(), request.size(), request.quantity()))
                .unit(new Unit(item.unitLabel(), toWon(userUnitPrice)))
                // DATETIME(3)이 반올림하므로 미리 자른다.
                .createdAt(clock.instant().truncatedTo(ChronoUnit.MILLIS));
        List<ReferencePrice> prices = basisFinder.find(item, product).stream()
                .filter(ReferencePrice.class::isInstance)
                .map(ReferencePrice.class::cast)
                .toList();
        if (prices.isEmpty()) {
            return noComparablePrice(request, response, userUnitPrice);
        }
        return judge(request, response, userUnitPrice, prices);
    }

    private Optional<JudgedProduct> findProduct(PriceCheckRequest request) {
        if (request.productId() == null) {
            return Optional.empty();
        }
        return Optional.of(judgeTargetQueryRepository
                .findProduct(request.itemId(), request.productId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND)));
    }

    private static BigDecimal calculateUnitPrice(
            PriceCheckRequest request, JudgedItem item, Optional<JudgedProduct> product) {
        BigDecimal unitPrice = UnitPriceCalculator.calculate(
                        request.toPurchase(),
                        product.flatMap(chosen -> chosen.packSize(item.judgeSource())),
                        item.compareBasis(),
                        item.judgeSource())
                .orElseThrow(() -> new InvalidFieldException(
                        "size",
                        JudgmentText.sizeGuide(item.name(), item.compareBasis().unit())));
        if (unitPrice.compareTo(HIGHEST_UNIT_PRICE) > 0) {
            throw new InvalidFieldException("size", "규격이 너무 작아요. 규격과 가격을 확인해 주세요.");
        }
        return unitPrice;
    }

    private static JudgedPrice noComparablePrice(
            PriceCheckRequest request, PriceCheckResponseBuilder response, BigDecimal userUnitPrice) {
        return new JudgedPrice(
                request,
                response.status(PriceCheckStatus.NOT_FOUND)
                        .notFoundReason(NotFoundReason.NO_COMPARABLE_DATA)
                        .judgments(List.of())
                        .sentence("비교할 수 있는 가격 근거가 없어요.")
                        .build(),
                userUnitPrice,
                null);
    }

    private static JudgedPrice judge(
            PriceCheckRequest request,
            PriceCheckResponseBuilder response,
            BigDecimal userUnitPrice,
            List<ReferencePrice> prices) {
        List<Judgment> judgments =
                prices.stream().map(price -> judge(userUnitPrice, price)).toList();
        ReferencePrice primaryPrice = prices.getFirst();
        return new JudgedPrice(
                request,
                response.status(PriceCheckStatus.JUDGED)
                        .primarySource(primaryPrice.source())
                        .judgments(judgments)
                        .sentence(judgments.stream()
                                .map(judgment -> JudgmentText.formalSentence(
                                        judgment.source(), judgment.verdict(), judgment.asOf()))
                                .collect(Collectors.joining(" ")))
                        .build(),
                userUnitPrice,
                primaryPrice.unitPrice());
    }

    private static Judgment judge(BigDecimal userUnitPrice, ReferencePrice price) {
        PriceVerdict result = VerdictCalculator.calculate(userUnitPrice, price.unitPrice(), price.band());
        return Judgment.builder()
                .source(price.source())
                .kind(JudgmentKind.FORMAL)
                .verdict(result.verdict())
                .diffPct(result.differencePercent())
                .bandPct(price.band().percent())
                .basisUnitPrice(toWon(price.unitPrice()))
                .basisLabel(JudgmentText.basisLabel(price.sampleKind(), price.sampleCount()))
                .sample(Sample.of(price.sampleKind(), price.sampleCount()))
                .fewSamples(price.fewSamples())
                .asOf(price.asOf())
                .build();
    }

    private static Product toProduct(JudgedProduct product) {
        return new Product(product.id(), product.name(), product.specLabel());
    }

    private static long toWon(BigDecimal price) {
        return price.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }
}
