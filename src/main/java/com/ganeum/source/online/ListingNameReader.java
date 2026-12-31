package com.ganeum.source.online;

import com.ganeum.catalog.AmountUnit;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 잘못 읽은 규격은 다른 상품의 가격을 섞으므로 애매하면 읽지 않는다. */
public final class ListingNameReader {

    // online_group.name의 길이
    static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_PACK_COUNT = 1000;
    // online_group.amount의 소수 자릿수
    private static final int MAX_AMOUNT_SCALE = 2;
    private static final BigDecimal MAX_AMOUNT = BigDecimal.valueOf(100_000);

    private static final Pattern SELLER = Pattern.compile("【[^】]*】|\\[?(?:뷰티나라|영양친구|건강나라|룽스)(?:_\\d+)?]?");
    private static final Pattern NOTICE =
            Pattern.compile("\\[\\s*(?:공식|정품|해외직배송|도착보장|본사직영|산지직송|슈퍼적립|n배송|new|etv)\\s*]", Pattern.CASE_INSENSITIVE);
    private static final Pattern LISTING_CODE = Pattern.compile(
            "\\(\\s*s?\\d{5,}[a-z]*\\s*\\)|\\[\\s*\\d{5,}\\s*]|_\\d{3,}|\\(ad\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern ONE_PLUS_ONE = Pattern.compile("(?<!\\d)[12]\\s*\\+\\s*1(?!\\d)");
    private static final Pattern ASSORTED = Pattern.compile("\\d+\\s*종|골라|택\\s*\\d|선택|혼합|모음|랜덤|옵션|세트구성");
    private static final Pattern AMOUNT_RANGE = Pattern.compile(
            "\\d\\s*(?:kg|g|ml|l)?\\s*[~-]\\s*\\d+(?:\\.\\d+)?\\s*(?:kg|g|ml|l)(?![a-z가-힣])", Pattern.CASE_INSENSITIVE);
    // 「3M 수세미」의 3M은 브랜드라서 대문자 M은 길이로 읽지 않는다.
    private static final Pattern AMOUNT = Pattern.compile(
            "(\\d+(?:,\\d{3})*(?:\\.\\d+)?)\\s*(kg|킬로그램|킬로|ml|리터|그램|미터|g|l|(?-i:m))(?![a-z가-힣])",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern COUNT = Pattern.compile(
            "(\\d+)\\s*(?:개입|개들이|박스|묶음|세트|봉지|티백|입|개|봉|팩|캔|병|매|롤|구|포|통|장|스틱|ea|box|pcs|p)(?![a-z가-힣])",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MULTIPLIED_COUNT = Pattern.compile(
            "(?:kg|g|ml|l)\\s*[x*]\\s*(\\d+)(?!\\s*(?:개|입|봉|팩|캔|병|매|롤|박스|세트|\\d))", Pattern.CASE_INSENSITIVE);
    private static final Pattern MULTIPLICATION =
            Pattern.compile("(?<=[\\da-z가-힣)])\\s*[x*]\\s*(?=\\d)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PROMOTION =
            Pattern.compile("무료배송|복합기획|기획|증정품|증정|특가|대용량|행사|정품|국내배송|당일발송|신상품|new|best", Pattern.CASE_INSENSITIVE);
    private static final Pattern NOT_NAME = Pattern.compile("[^0-9a-z가-힣%.]");
    private static final Pattern DECORATION = Pattern.compile("[^0-9A-Za-z가-힣%.&·]+");

    private static final Map<String, AmountScale> SCALES = Map.ofEntries(
            Map.entry("kg", new AmountScale(AmountUnit.G, 1000)),
            Map.entry("킬로그램", new AmountScale(AmountUnit.G, 1000)),
            Map.entry("킬로", new AmountScale(AmountUnit.G, 1000)),
            Map.entry("g", new AmountScale(AmountUnit.G, 1)),
            Map.entry("그램", new AmountScale(AmountUnit.G, 1)),
            Map.entry("l", new AmountScale(AmountUnit.ML, 1000)),
            Map.entry("리터", new AmountScale(AmountUnit.ML, 1000)),
            Map.entry("ml", new AmountScale(AmountUnit.ML, 1)),
            Map.entry("m", new AmountScale(AmountUnit.M, 1)),
            Map.entry("미터", new AmountScale(AmountUnit.M, 1)));

    private ListingNameReader() {}

    public static String clean(String name) {
        return NOT_NAME.matcher(name.toLowerCase(Locale.ROOT)).replaceAll("");
    }

    static String withoutSellerMarks(String listingName) {
        String text = Normalizer.normalize(listingName, Normalizer.Form.NFKC)
                .replace("&amp;", "&")
                .replace('×', '*');
        text = SELLER.matcher(text).replaceAll(" ");
        text = NOTICE.matcher(text).replaceAll(" ");
        return LISTING_CODE.matcher(text).replaceAll(" ");
    }

    public static Reading read(String listingName) {
        String text = withoutSellerMarks(listingName);
        // 1+1은 두 개 값인지 한 개 값인지 판매글마다 달라서 읽지 않는다.
        if (ONE_PLUS_ONE.matcher(text).find()) {
            return Reading.excluded(ExcludedReason.UNPARSED);
        }
        if (text.contains("+") || ASSORTED.matcher(text).find()) {
            return Reading.excluded(ExcludedReason.MIXED_SET);
        }
        if (AMOUNT_RANGE.matcher(text).find()) {
            return Reading.excluded(ExcludedReason.UNPARSED);
        }
        return readSpec(text).map(Reading::of).orElseGet(() -> Reading.excluded(ExcludedReason.UNPARSED));
    }

    private static Optional<ListingName> readSpec(String text) {
        Set<Amount> amounts = findAmounts(text);
        String withoutAmounts =
                AMOUNT.matcher(MULTIPLICATION.matcher(text).replaceAll(" ")).replaceAll(" ");
        Set<Integer> counts = findCounts(withoutAmounts);
        Matcher multipliedCount = MULTIPLIED_COUNT.matcher(text);
        if (counts.isEmpty() && multipliedCount.find()) {
            String count = multipliedCount.group(1);
            counts = Set.of(parseCount(count));
            withoutAmounts = withoutAmounts.replaceFirst("(?<![\\d.])" + count + "(?![\\d.])", " ");
        }
        Optional<Amount> amount = findSingleAmount(amounts, counts);
        if (amount.isEmpty() || counts.size() > 1) {
            return Optional.empty();
        }
        if (amounts.size() == 1 && isCountedOnlyBeforeAmount(text)) {
            return Optional.empty();
        }
        int packCount = counts.stream().findFirst().orElse(1);
        String displayName = toDisplayName(withoutAmounts);
        String cleanName = clean(displayName);
        boolean isUsable = cleanName.length() >= 2
                && displayName.length() <= MAX_NAME_LENGTH
                && packCount >= 1
                && packCount <= MAX_PACK_COUNT
                && amount.get().value().signum() > 0
                && amount.get().value().scale() <= MAX_AMOUNT_SCALE
                && amount.get().value().compareTo(MAX_AMOUNT) <= 0;
        if (!isUsable) {
            return Optional.empty();
        }
        return Optional.of(new ListingName(
                cleanName, displayName, amount.get().value(), amount.get().unit(), packCount));
    }

    // 「신라면 5개 600g」의 600g은 전체 용량이고 「휴지 30롤 27m」의 27m은 한 개 용량이라 순서만으로는 알 수 없다.
    private static boolean isCountedOnlyBeforeAmount(String text) {
        Matcher amount = AMOUNT.matcher(text);
        Matcher count = COUNT.matcher(text);
        if (!amount.find() || !count.find()) {
            return false;
        }
        return COUNT.matcher(text).results().allMatch(result -> result.start() < amount.start());
    }

    private static Set<Amount> findAmounts(String text) {
        Set<Amount> amounts = new LinkedHashSet<>();
        Matcher matcher = AMOUNT.matcher(text);
        while (matcher.find()) {
            AmountScale scale = SCALES.get(matcher.group(2).toLowerCase(Locale.ROOT));
            BigDecimal value = new BigDecimal(matcher.group(1).replace(",", ""))
                    .multiply(BigDecimal.valueOf(scale.multiplier()))
                    .stripTrailingZeros();
            amounts.add(new Amount(value, scale.unit()));
        }
        return amounts;
    }

    private static Set<Integer> findCounts(String text) {
        Set<Integer> counts = new TreeSet<>();
        Matcher matcher = COUNT.matcher(text);
        while (matcher.find()) {
            counts.add(parseCount(matcher.group(1)));
        }
        return counts;
    }

    private static int parseCount(String digits) {
        if (digits.length() > 6) {
            return Integer.MAX_VALUE;
        }
        return Integer.parseInt(digits);
    }

    private static Optional<Amount> findSingleAmount(Set<Amount> amounts, Collection<Integer> counts) {
        if (amounts.size() == 1) {
            return amounts.stream().findFirst();
        }
        if (amounts.size() != 2) {
            return Optional.empty();
        }
        List<Amount> sorted = new ArrayList<>(amounts);
        sorted.sort((first, second) -> first.value().compareTo(second.value()));
        Amount smaller = sorted.getFirst();
        Amount larger = sorted.getLast();
        boolean isTotal = smaller.unit() == larger.unit()
                && counts.stream()
                        .anyMatch(count -> smaller.value()
                                        .multiply(BigDecimal.valueOf(count))
                                        .compareTo(larger.value())
                                == 0);
        if (isTotal) {
            return Optional.of(smaller);
        }
        return Optional.empty();
    }

    private static String toDisplayName(String withoutAmounts) {
        String name = COUNT.matcher(withoutAmounts).replaceAll(" ");
        name = PROMOTION.matcher(name).replaceAll(" ");
        return DECORATION.matcher(name).replaceAll(" ").strip();
    }

    public record Reading(ListingName name, ExcludedReason excludedReason) {

        static Reading of(ListingName name) {
            return new Reading(name, null);
        }

        static Reading excluded(ExcludedReason reason) {
            return new Reading(null, reason);
        }
    }

    private record Amount(BigDecimal value, AmountUnit unit) {}

    private record AmountScale(AmountUnit unit, int multiplier) {}
}
