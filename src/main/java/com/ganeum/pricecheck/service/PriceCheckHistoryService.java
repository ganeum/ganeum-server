package com.ganeum.pricecheck.service;

import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import com.ganeum.pricecheck.repository.query.PriceCheckQueryRepository;
import com.ganeum.pricecheck.repository.query.PriceCheckQueryRepository.SavedResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@Service
@RequiredArgsConstructor
public class PriceCheckHistoryService {

    private final PriceCheckQueryRepository priceCheckQueryRepository;
    private final JsonMapper jsonMapper;

    @Transactional(readOnly = true)
    public JsonNode getPriceCheck(long accountId, long priceCheckId) {
        SavedResult saved = priceCheckQueryRepository
                .findResult(priceCheckId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        if (saved.accountId() != accountId) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        ObjectNode result = (ObjectNode) jsonMapper.readTree(saved.result());
        return result.put("id", saved.id());
    }
}
