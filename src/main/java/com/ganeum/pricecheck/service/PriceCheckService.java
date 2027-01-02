package com.ganeum.pricecheck.service;

import com.ganeum.pricecheck.dto.PriceCheckRequest;
import com.ganeum.pricecheck.dto.PriceCheckResponse;
import com.ganeum.pricecheck.entity.CheckVia;
import com.ganeum.pricecheck.entity.PriceCheck;
import com.ganeum.pricecheck.entity.PriceCheckStatus;
import com.ganeum.pricecheck.repository.command.PriceCheckRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class PriceCheckService {

    private final PriceJudge priceJudge;
    private final PriceCheckRepository priceCheckRepository;
    private final JsonMapper jsonMapper;

    @Transactional
    public PriceCheckResponse check(long accountId, PriceCheckRequest request) {
        JudgedPrice judged = priceJudge.judge(request);
        if (judged.response().status() == PriceCheckStatus.NOT_FOUND) {
            return judged.response();
        }
        return save(accountId, judged);
    }

    private PriceCheckResponse save(long accountId, JudgedPrice judged) {
        PriceCheckRequest request = judged.request();
        PriceCheckResponse response = judged.response();
        PriceCheck saved = priceCheckRepository.save(PriceCheck.builder()
                .accountId(accountId)
                .itemId(request.itemId())
                .productId(request.productId())
                .via(CheckVia.DIRECT)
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
}
