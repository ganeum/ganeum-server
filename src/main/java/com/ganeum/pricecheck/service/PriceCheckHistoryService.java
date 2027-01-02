package com.ganeum.pricecheck.service;

import com.ganeum.catalog.PurchaseLabel;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import com.ganeum.global.pagination.IdCursor;
import com.ganeum.pricecheck.dto.PriceCheckListResponse;
import com.ganeum.pricecheck.dto.PriceCheckListResponse.PriceCheckSummary;
import com.ganeum.pricecheck.dto.PriceCheckResponse.Item;
import com.ganeum.pricecheck.repository.command.PriceCheckRepository;
import com.ganeum.pricecheck.repository.query.PriceCheckQueryRepository;
import com.ganeum.pricecheck.repository.query.PriceCheckQueryRepository.SavedPriceCheck;
import com.ganeum.pricecheck.repository.query.PriceCheckQueryRepository.SavedResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@Service
@RequiredArgsConstructor
public class PriceCheckHistoryService {

    private final PriceCheckQueryRepository priceCheckQueryRepository;
    private final PriceCheckRepository priceCheckRepository;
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

    @Transactional(readOnly = true)
    public PriceCheckListResponse getPriceChecks(long accountId, String cursor, int limit) {
        List<PriceCheckSummary> fetchedItems =
                priceCheckQueryRepository.findPage(accountId, IdCursor.decode(cursor), limit + 1).stream()
                        .map(PriceCheckHistoryService::toSummary)
                        .toList();
        if (fetchedItems.size() <= limit) {
            return new PriceCheckListResponse(fetchedItems, null);
        }
        List<PriceCheckSummary> pageItems = fetchedItems.subList(0, limit);
        return new PriceCheckListResponse(
                pageItems, IdCursor.encode(pageItems.getLast().id()));
    }

    // 되묻기 답변과 교착이 생길 수 있다.
    @Retryable(includes = PessimisticLockingFailureException.class, delay = 50, jitter = 25)
    @Transactional
    public void deletePriceChecks(long accountId) {
        priceCheckRepository.deleteAllByAccountId(accountId);
    }

    private static PriceCheckSummary toSummary(SavedPriceCheck priceCheck) {
        return new PriceCheckSummary(
                priceCheck.id(),
                labelOf(priceCheck),
                new Item(priceCheck.itemId(), priceCheck.itemName(), priceCheck.iconKey()),
                priceCheck.price(),
                priceCheck.verdict(),
                priceCheck.createdAt());
    }

    private static String labelOf(SavedPriceCheck priceCheck) {
        if (priceCheck.productName() != null) {
            return PurchaseLabel.ofProduct(priceCheck.productName(), priceCheck.quantity());
        }
        return PurchaseLabel.ofItem(
                priceCheck.itemName(),
                priceCheck.compareUnit(),
                priceCheck.compareLabel(),
                priceCheck.sizeAmount(),
                priceCheck.sizeUnit(),
                priceCheck.quantity());
    }
}
