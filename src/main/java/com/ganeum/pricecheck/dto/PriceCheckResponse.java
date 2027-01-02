package com.ganeum.pricecheck.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ganeum.pricecheck.entity.PriceCheckStatus;
import com.ganeum.pricecheck.entity.PriceLabel;
import com.ganeum.pricecheck.judgment.JudgmentKind;
import com.ganeum.pricecheck.judgment.JudgmentSource;
import com.ganeum.pricecheck.judgment.RangePosition;
import com.ganeum.pricecheck.judgment.SampleKind;
import com.ganeum.pricecheck.judgment.StorePrices;
import com.ganeum.pricecheck.judgment.Verdict;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import lombok.Builder;
import lombok.With;

@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PriceCheckResponse(
        @With Long id,
        PriceCheckStatus status,
        Item item,
        @JsonInclude Product product,
        Input input,
        Unit unit,
        JudgmentSource primarySource,
        List<Judgment> judgments,
        String sentence,
        List<LikelyProduct> likely,
        Boolean more,
        Question question,
        @With String choiceToken,
        NotFoundReason notFoundReason,
        Instant createdAt) {

    public record Item(long id, String name, String iconKey) {}

    public record Product(long id, String name, String size) {}

    public record Input(int price, PriceLabel priceLabel, PurchaseSize size, int quantity) {}

    public record Unit(String label, long userUnitPrice) {}

    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Judgment(
            JudgmentSource source,
            JudgmentKind kind,
            Verdict verdict,
            BigDecimal diffPct,
            BigDecimal bandPct,
            Long basisUnitPrice,
            String basisLabel,
            Range range,
            RangePosition position,
            Sample sample,
            boolean fewSamples,
            LocalDate asOf,
            @With StorePrices storePrices) {}

    public record Range(long low, long high) {}

    public record LikelyProduct(long id, String label) {}

    public record Question(QuestionReason reason, String title, List<Option> options) {}

    public record Option(String id, String label, String detail) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Sample(Integer stores, Integer regions, Integer posts, Integer products) {

        public static Sample of(SampleKind kind, int count) {
            return switch (kind) {
                case STORES, MARKETS -> new Sample(count, null, null, null);
                case REGIONS -> new Sample(null, count, null, null);
                case POSTS -> new Sample(null, null, count, null);
                case PRODUCTS -> new Sample(null, null, null, count);
            };
        }
    }
}
