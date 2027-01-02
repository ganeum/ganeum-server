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
import com.ganeum.pricecheck.dto.PriceCheckResponse.LikelyProduct;
import com.ganeum.pricecheck.dto.PriceCheckResponse.PriceCheckResponseBuilder;
import com.ganeum.pricecheck.dto.PriceCheckResponse.Product;
import com.ganeum.pricecheck.dto.PriceCheckResponse.Unit;
import com.ganeum.pricecheck.entity.PriceCheckStatus;
import com.ganeum.pricecheck.judgment.Basis;
import com.ganeum.pricecheck.judgment.Basis.ItemRange;
import com.ganeum.pricecheck.judgment.Basis.ReferencePrice;
import com.ganeum.pricecheck.judgment.JudgmentText;
import com.ganeum.pricecheck.judgment.LikelyProducts;
import com.ganeum.pricecheck.judgment.RangePosition;
import com.ganeum.pricecheck.judgment.UnitPriceCalculator;
import com.ganeum.pricecheck.repository.query.JudgeTargetQueryRepository;
import com.ganeum.pricecheck.repository.query.JudgeTargetQueryRepository.JudgedItem;
import com.ganeum.pricecheck.repository.query.JudgeTargetQueryRepository.JudgedProduct;
import java.math.BigDecimal;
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
                .unit(new Unit(item.unitLabel(), Won.of(userUnitPrice)))
                // DATETIME(3)이 반올림하므로 미리 자른다.
                .createdAt(clock.instant().truncatedTo(ChronoUnit.MILLIS));
        List<Basis> bases = basisFinder.find(item, product);
        if (bases.isEmpty()) {
            return noComparablePrice(request, response, userUnitPrice);
        }
        List<Judgment> judgments = bases.stream()
                .map(basis -> SourceJudge.judge(userUnitPrice, basis))
                .toList();
        response.primarySource(bases.getFirst().source()).judgments(judgments);
        return switch (bases.getFirst()) {
            case ReferencePrice price ->
                new JudgedPrice(
                        request,
                        response.status(PriceCheckStatus.JUDGED)
                                .sentence(judgments.stream()
                                        .map(judgment -> JudgmentText.formalSentence(
                                                judgment.source(), judgment.verdict(), judgment.asOf()))
                                        .collect(Collectors.joining(" ")))
                                .build(),
                        userUnitPrice,
                        price.unitPrice());
            case ItemRange range -> judgeByRange(request, response, userUnitPrice, item, range);
        };
    }

    private Optional<JudgedProduct> findProduct(PriceCheckRequest request) {
        if (request.productId() == null) {
            return Optional.empty();
        }
        if (request.notListed()) {
            throw new InvalidFieldException("notListed", "상품을 골랐으면 「목록에 없어요」를 함께 보낼 수 없어요.");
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

    private JudgedPrice judgeByRange(
            PriceCheckRequest request,
            PriceCheckResponseBuilder response,
            BigDecimal userUnitPrice,
            JudgedItem item,
            ItemRange range) {
        response.status(PriceCheckStatus.JUDGED_REFERENCE)
                .sentence(JudgmentText.referenceSentence(item.name(), range, RangePosition.of(userUnitPrice, range)));
        if (request.lacksProduct()) {
            List<LikelyProduct> likelyProducts =
                    LikelyProducts.findClosest(basisFinder.findProductsInRange(item, range), userUnitPrice).stream()
                            .map(product -> new LikelyProduct(product.id(), product.name()))
                            .toList();
            response.likely(likelyProducts)
                    .more(judgeTargetQueryRepository.countProducts(item.id()) > likelyProducts.size());
        }
        return new JudgedPrice(request, response.build(), userUnitPrice, null);
    }

    private static Product toProduct(JudgedProduct product) {
        return new Product(product.id(), product.name(), product.specLabel());
    }
}
