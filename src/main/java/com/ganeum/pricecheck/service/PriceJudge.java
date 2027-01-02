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
import com.ganeum.pricecheck.dto.PriceCheckResponse.Option;
import com.ganeum.pricecheck.dto.PriceCheckResponse.PriceCheckResponseBuilder;
import com.ganeum.pricecheck.dto.PriceCheckResponse.Product;
import com.ganeum.pricecheck.dto.PriceCheckResponse.Question;
import com.ganeum.pricecheck.dto.PriceCheckResponse.Unit;
import com.ganeum.pricecheck.dto.QuestionReason;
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

    private static final int OPTION_COUNT = 4;
    private static final int SHORTEST_NAME_TO_COMPARE = 2;

    private final JudgeTargetQueryRepository judgeTargetQueryRepository;
    private final BasisFinder basisFinder;
    private final StorePriceFinder storePriceFinder;
    private final Clock clock;

    JudgedPrice judge(PriceCheckRequest request) {
        return judge(findTarget(request));
    }

    JudgedPrice judgeOrAsk(PriceCheckRequest request) {
        Target target = findTarget(request);
        return ask(target).orElseGet(() -> judge(target));
    }

    private Optional<JudgedPrice> ask(Target target) {
        PriceCheckRequest request = target.request();
        String cleanName = request.cleanProductName();
        if (!request.notListed() || cleanName.length() < SHORTEST_NAME_TO_COMPARE) {
            return Optional.empty();
        }
        List<Option> options =
                judgeTargetQueryRepository.findSimilarProducts(target.item().id(), cleanName, OPTION_COUNT).stream()
                        .map(product -> new Option(String.valueOf(product.id()), product.name(), product.specLabel()))
                        .toList();
        if (options.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(target.toJudgedPrice(
                startResponse(target)
                        .status(PriceCheckStatus.NEEDS_CHOICE)
                        .judgments(List.of())
                        .question(new Question(QuestionReason.AMBIGUOUS_PRODUCT, "혹시 이 상품인가요?", options))
                        .sentence("비슷한 상품이 있어요. 맞는 상품을 골라 주세요."),
                null));
    }

    private JudgedPrice judge(Target target) {
        PriceCheckResponseBuilder response = startResponse(target);
        List<Basis> bases = basisFinder.find(target.item(), target.product());
        if (bases.isEmpty()) {
            return target.toJudgedPrice(
                    response.status(PriceCheckStatus.NOT_FOUND)
                            .notFoundReason(NotFoundReason.NO_COMPARABLE_DATA)
                            .judgments(List.of())
                            .sentence("비교할 수 있는 가격 근거가 없어요."),
                    null);
        }
        List<Judgment> judgments = bases.stream()
                .map(basis -> SourceJudge.judge(target.userUnitPrice(), basis))
                .map(judgment -> storePriceFinder.addStorePrices(
                        judgment, target.item(), target.product(), target.userUnitPrice()))
                .toList();
        response.primarySource(bases.getFirst().source()).judgments(judgments);
        return switch (bases.getFirst()) {
            case ReferencePrice price ->
                target.toJudgedPrice(
                        response.status(PriceCheckStatus.JUDGED).sentence(formalSentence(judgments)),
                        price.unitPrice());
            case ItemRange range ->
                target.toJudgedPrice(
                        withLikelyProducts(response, target, range)
                                .status(PriceCheckStatus.JUDGED_REFERENCE)
                                .sentence(JudgmentText.referenceSentence(
                                        target.item().name(), range, RangePosition.of(target.userUnitPrice(), range))),
                        null);
        };
    }

    private static String formalSentence(List<Judgment> judgments) {
        return judgments.stream()
                .map(judgment -> JudgmentText.formalSentence(judgment.source(), judgment.verdict(), judgment.asOf()))
                .collect(Collectors.joining(" "));
    }

    private PriceCheckResponseBuilder withLikelyProducts(
            PriceCheckResponseBuilder response, Target target, ItemRange range) {
        if (!target.request().lacksProduct()) {
            return response;
        }
        List<LikelyProduct> likelyProducts =
                LikelyProducts.findClosest(
                                basisFinder.findProductsInRange(target.item(), range), target.userUnitPrice())
                        .stream()
                        .map(product -> new LikelyProduct(product.id(), product.name()))
                        .toList();
        int productCount =
                judgeTargetQueryRepository.countProducts(target.item().id());
        return response.likely(likelyProducts).more(productCount > likelyProducts.size());
    }

    private PriceCheckResponseBuilder startResponse(Target target) {
        PriceCheckRequest request = target.request();
        JudgedItem item = target.item();
        return PriceCheckResponse.builder()
                .item(new Item(item.id(), item.name(), item.iconKey()))
                .product(target.product().map(PriceJudge::toProduct).orElse(null))
                .input(new Input(request.price(), request.priceLabel(), request.size(), request.quantity()))
                .unit(new Unit(item.unitLabel(), Won.of(target.userUnitPrice())))
                // DATETIME(3)이 반올림하므로 미리 자른다.
                .createdAt(clock.instant().truncatedTo(ChronoUnit.MILLIS));
    }

    private Target findTarget(PriceCheckRequest request) {
        JudgedItem item = judgeTargetQueryRepository
                .findItem(request.itemId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        Optional<JudgedProduct> product = findProduct(request);
        return new Target(request, item, product, calculateUnitPrice(request, item, product));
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

    private static Product toProduct(JudgedProduct product) {
        return new Product(product.id(), product.name(), product.specLabel());
    }

    private record Target(
            PriceCheckRequest request, JudgedItem item, Optional<JudgedProduct> product, BigDecimal userUnitPrice) {

        JudgedPrice toJudgedPrice(PriceCheckResponseBuilder response, BigDecimal basisUnitPrice) {
            return new JudgedPrice(request, response.build(), userUnitPrice, basisUnitPrice);
        }
    }
}
