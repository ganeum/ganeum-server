package com.ganeum.pricecheck.judgment;

import com.ganeum.catalog.AmountUnit;
import com.ganeum.pricecheck.judgment.Basis.ItemRange;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public final class JudgmentText {

    private static final DateTimeFormatter MONTH_DAY = DateTimeFormatter.ofPattern("M월 d일");

    private JudgmentText() {}

    public static String basisLabel(SampleKind sampleKind, int sampleCount) {
        return switch (sampleKind) {
            case STORES -> "전국 " + sampleCount + "곳 중앙값";
            case MARKETS -> "전국 " + sampleCount + "곳 평균";
            case REGIONS -> "전국 " + sampleCount + "개 지역 평균";
            case POSTS -> "온라인 " + sampleCount + "건 중앙값";
            case PRODUCTS -> "상품 " + sampleCount + "개의 가격 범위";
        };
    }

    public static String formalSentence(JudgmentSource source, Verdict verdict, LocalDate asOf) {
        return asOf.format(MONTH_DAY) + " " + basisName(source) + " " + phrase(verdict) + ".";
    }

    public static String sizeGuide(String itemName, AmountUnit compareUnit) {
        return itemName + " 가격은 "
                + switch (compareUnit) {
                    case EA -> "개수로 비교해요. 규격에 몇 개인지 입력해 주세요.";
                    case G -> "무게로 비교해요. 규격을 g이나 kg으로 입력해 주세요.";
                    case ML -> "용량으로 비교해요. 규격을 ml이나 L로 입력해 주세요.";
                    case M -> "길이로 비교해요. 규격을 m로 입력해 주세요.";
                };
    }

    public static String referenceSentence(String itemName, ItemRange range, RangePosition position) {
        String surveyed = range.asOf().format(MONTH_DAY) + "에 조사한 " + itemName + " 상품 ";
        if (range.productCount() == 1) {
            return surveyed + "하나" + comparedWithOnlyProduct(position) + ".";
        }
        return surveyed + range.productCount() + "개 중에서 " + placeInRange(position) + ".";
    }

    private static String comparedWithOnlyProduct(RangePosition position) {
        return switch (position) {
            case LOW -> "보다 싸요";
            case MID -> "와 값이 같아요";
            case HIGH -> "보다 비싸요";
        };
    }

    private static String placeInRange(RangePosition position) {
        return switch (position) {
            case LOW -> "싼 쪽이에요";
            case MID -> "가운데쯤이에요";
            case HIGH -> "비싼 쪽이에요";
        };
    }

    private static String basisName(JudgmentSource source) {
        return switch (source) {
            case CHAMGAGYEOK -> "마트 정가로는";
            case KAMIS -> "시장과 마트 조사 가격으로는";
            case ONLINE -> "온라인 판매가로는";
            case ITEM_RANGE -> throw new IllegalArgumentException("품목 범위로는 정식 판정을 하지 않는다");
        };
    }

    private static String phrase(Verdict verdict) {
        return switch (verdict) {
            case CHEAP -> "싼 편이에요";
            case NORMAL -> "보통이에요";
            case EXPENSIVE -> "비싼 편이에요";
            case REFERENCE -> throw new IllegalArgumentException("참고 판정은 싸다, 비싸다로 말하지 않는다");
        };
    }
}
