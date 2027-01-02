package com.ganeum.pricecheck.service;

import com.ganeum.global.error.InvalidFieldException;
import com.ganeum.pricecheck.dto.ChoiceRequest;
import com.ganeum.pricecheck.dto.PriceCheckRequest;
import com.ganeum.pricecheck.dto.PriceCheckResponse;
import com.ganeum.pricecheck.entity.CheckVia;
import com.ganeum.pricecheck.entity.PriceCheck;
import com.ganeum.pricecheck.entity.PriceCheckStatus;
import com.ganeum.pricecheck.repository.command.PriceCheckRepository;
import com.ganeum.pricecheck.repository.query.JudgeTargetQueryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class PriceCheckService {

    private static final int RECORD_NAME_MAX_LENGTH = 60;

    private final PriceJudge priceJudge;
    private final ChoiceTokenService choiceTokenService;
    private final JudgeTargetQueryRepository judgeTargetQueryRepository;
    private final PriceCheckRepository priceCheckRepository;
    private final JsonMapper jsonMapper;

    @Transactional
    public PriceCheckResponse check(long accountId, PriceCheckRequest request) {
        return respond(accountId, priceJudge.judgeOrAsk(request));
    }

    @Transactional
    public PriceCheckResponse answer(long accountId, ChoiceRequest choice) {
        if (choice.notListed() == (choice.optionId() != null)) {
            throw new InvalidFieldException("optionId", "고른 상품과 「목록에 없어요」 가운데 하나만 보내 주세요.");
        }
        ChoiceState state = choiceTokenService.use(accountId, choice.choiceToken());
        JudgedPrice judged = priceJudge.judge(applyChoice(state.request(), choice));
        if (state.referenceCheckId() != null && judged.response().status() != PriceCheckStatus.NOT_FOUND) {
            priceCheckRepository.deleteSavedCheck(state.referenceCheckId());
        }
        return respond(accountId, judged);
    }

    private PriceCheckRequest applyChoice(PriceCheckRequest request, ChoiceRequest choice) {
        if (choice.notListed()) {
            return request.withoutListedProduct(choice.productName());
        }
        return judgeTargetQueryRepository
                .findProduct(request.itemId(), Long.parseLong(choice.optionId()))
                .map(product -> request.withProduct(product.id()))
                .orElseThrow(() -> new InvalidFieldException("optionId", "고를 수 없는 상품이에요."));
    }

    private PriceCheckResponse respond(long accountId, JudgedPrice judged) {
        PriceCheckResponse response = judged.response();
        return switch (response.status()) {
            case NOT_FOUND -> response;
            case NEEDS_CHOICE ->
                response.withChoiceToken(choiceTokenService.issue(accountId, new ChoiceState(judged.request(), null)));
            case JUDGED -> save(accountId, judged);
            case JUDGED_REFERENCE -> {
                PriceCheckResponse saved = save(accountId, judged);
                if (!judged.request().lacksProduct()) {
                    yield saved;
                }
                yield saved.withChoiceToken(
                        choiceTokenService.issue(accountId, new ChoiceState(judged.request(), saved.id())));
            }
        };
    }

    private PriceCheckResponse save(long accountId, JudgedPrice judged) {
        PriceCheckRequest request = judged.request();
        PriceCheckResponse response = judged.response();
        PriceCheck saved = priceCheckRepository.save(PriceCheck.builder()
                .accountId(accountId)
                .itemId(request.itemId())
                .productId(request.productId())
                .via(CheckVia.DIRECT)
                .notListed(request.notListed())
                .recordName(findRecordName(request))
                .inputPrice(request.price())
                .priceLabel(request.priceLabel())
                .sizeAmount(request.size().amount())
                .sizeUnit(request.size().unit())
                .quantity(request.quantity())
                .status(response.status())
                .primarySource(response.primarySource())
                .verdict(response.judgments().getFirst().verdict())
                .unitLabel(response.unit().label())
                .userUnitPrice(judged.userUnitPrice())
                .basisUnitPrice(judged.basisUnitPrice())
                .result(jsonMapper.writeValueAsString(response))
                .createdAt(response.createdAt())
                .build());
        return response.withId(saved.getId());
    }

    private static String findRecordName(PriceCheckRequest request) {
        String cleanName = request.cleanProductName();
        if (!request.notListed() || cleanName.isEmpty()) {
            return null;
        }
        int nameLength = cleanName.codePointCount(0, cleanName.length());
        return cleanName.substring(0, cleanName.offsetByCodePoints(0, Math.min(nameLength, RECORD_NAME_MAX_LENGTH)));
    }
}
