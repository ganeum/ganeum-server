package com.ganeum.catalog;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 규칙을 바꾸면 이미 만든 상품의 비교용 이름과 맞지 않는다. */
public record ProductName(List<String> words, String specLabel, int packCount) {

    private static final Pattern PROMOTION = Pattern.compile("복합기획|기획|증정|1\\+1|특가|대용량");
    private static final Pattern BRACKET = Pattern.compile("\\(([^()]*)\\)");
    private static final Pattern AMOUNT =
            Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(kg|ml|cm|개입|입|개|봉|매|구|팩|캔|세트|번들|롤|ea|인|g|l|m)(?![a-z가-힣])");
    private static final Pattern TRAILING_AMOUNT = Pattern.compile("(?<=\\s)\\d+(?:\\.\\d+)?\\s*(?:kg|g|ml|l)\\s*$");
    private static final Pattern PUNCTUATION = Pattern.compile("[()\\[\\],/]");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    // 매와 구, 롤은 한 봉지 안에 든 수라서 묶음 개수로 보지 않는다.
    private static final Map<String, SpecUnit> SPEC_UNITS = Map.ofEntries(
            Map.entry("kg", new SpecUnit("g", 1000, false)),
            Map.entry("g", new SpecUnit("g", 1, false)),
            Map.entry("l", new SpecUnit("ml", 1000, false)),
            Map.entry("ml", new SpecUnit("ml", 1, false)),
            Map.entry("개입", new SpecUnit("개", 1, true)),
            Map.entry("입", new SpecUnit("개", 1, true)),
            Map.entry("개", new SpecUnit("개", 1, true)),
            Map.entry("봉", new SpecUnit("개", 1, true)),
            Map.entry("팩", new SpecUnit("개", 1, true)),
            Map.entry("캔", new SpecUnit("개", 1, true)),
            Map.entry("세트", new SpecUnit("개", 1, true)),
            Map.entry("번들", new SpecUnit("개", 1, true)),
            Map.entry("ea", new SpecUnit("개", 1, true)),
            Map.entry("매", new SpecUnit("개", 1, false)),
            Map.entry("구", new SpecUnit("개", 1, false)),
            Map.entry("롤", new SpecUnit("롤", 1, false)),
            Map.entry("m", new SpecUnit("m", 1, false)),
            Map.entry("cm", new SpecUnit("cm", 1, false)),
            Map.entry("인", new SpecUnit("인분", 1, false)));

    public static ProductName of(String name) {
        String text = Normalizer.normalize(name, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replace("×", "*")
                .replace(" x ", "*");
        String spec = findSpec(text);
        if (spec.isEmpty()) {
            spec = findTrailingAmount(text);
            text = text.substring(0, text.length() - spec.length());
        } else {
            text = text.replace("(" + spec + ")", " ");
        }
        text = PROMOTION.matcher(text).replaceAll(" ");
        text = PUNCTUATION.matcher(text).replaceAll(" ");
        List<String> words =
                WHITESPACE.splitAsStream(text).filter(word -> !word.isEmpty()).toList();

        List<String> labels = new ArrayList<>();
        int packCount = 1;
        Matcher amounts = AMOUNT.matcher(spec);
        while (amounts.find()) {
            BigDecimal amount = new BigDecimal(amounts.group(1));
            SpecUnit unit = SPEC_UNITS.get(amounts.group(2));
            labels.add(unit.label(amount));
            if (unit.countsPacks()) {
                packCount = amount.intValue();
            }
        }
        return new ProductName(words, String.join("×", labels), packCount);
    }

    public String cleanName() {
        return String.join("", words);
    }

    private static String findSpec(String text) {
        return BRACKET.matcher(text)
                .results()
                .map(result -> result.group(1))
                .filter(inner -> AMOUNT.matcher(inner).find())
                .reduce("", (earlier, later) -> later);
    }

    private static String findTrailingAmount(String text) {
        Matcher trailingAmount = TRAILING_AMOUNT.matcher(text);
        if (trailingAmount.find()) {
            return trailingAmount.group();
        }
        return "";
    }

    private record SpecUnit(String symbol, int multiplier, boolean countsPacks) {

        String label(BigDecimal amount) {
            return amount.multiply(BigDecimal.valueOf(multiplier))
                            .stripTrailingZeros()
                            .toPlainString()
                    + symbol;
        }
    }
}
