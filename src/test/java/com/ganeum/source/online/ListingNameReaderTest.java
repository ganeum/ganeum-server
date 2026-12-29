package com.ganeum.source.online;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.catalog.AmountUnit;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ListingNameReaderTest {

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "오뚜기 열라면 120g, 20개 (51588308) | 오뚜기열라면 | 오뚜기 열라면 | 120 | G | 20",
                "신라면 120g*5 | 신라면 | 신라면 | 120 | G | 5",
                "신라면 120g×5개입 | 신라면 | 신라면 | 120 | G | 5",
                "짜파게티 140g 5개 700g | 짜파게티 | 짜파게티 | 140 | G | 5",
                "【셀러허브】 샘표 진간장 금F-3 500ml 24병 (S37337430) | 샘표진간장금f3 | 샘표 진간장 금F 3 | 500 | ML | 24",
                "【해표】 [대용량] 해표 식용유 1.8L | 해표식용유 | 해표 식용유 | 1800 | ML | 1",
                "샘표 진간장 금F3 860ml_26143015 | 샘표진간장금f3 | 샘표 진간장 금F3 | 860 | ML | 1",
                "크린랩 30cm 100m | 크린랩30cm | 크린랩 30cm | 100 | M | 1"
            })
    @DisplayName("한 개 용량과 묶음 수를 읽고, 이름에서 판매자와 관리 번호를 뺀다")
    void readsSpec(
            String listingName,
            String cleanName,
            String displayName,
            BigDecimal amount,
            AmountUnit unit,
            int packCount) {
        // when
        ListingNameReader.Reading reading = ListingNameReader.read(listingName);

        // then
        assertThat(reading.excludedReason()).isNull();
        assertThat(reading.name().cleanName()).isEqualTo(cleanName);
        assertThat(reading.name().displayName()).isEqualTo(displayName);
        assertThat(reading.name().amount()).isEqualByComparingTo(amount);
        assertThat(reading.name().unit()).isEqualTo(unit);
        assertThat(reading.name().packCount()).isEqualTo(packCount);
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "신라면컵 65g 4개 + 짜파게티범벅 70g 4개 | MIXED_SET",
                "오뚜기 컵밥 280g 10종 골라담기 | MIXED_SET",
                "신라면 120g 5개 1+1 | UNPARSED",
                "사과 1~2kg | UNPARSED",
                "신라면 5개 | UNPARSED",
                "신라면 120g 5개 8봉 | UNPARSED",
                "비비고 왕교자 1.05kg 455g | UNPARSED",
                "120g 5개 | UNPARSED",
                "농심 신라면 5개 600g | UNPARSED",
                "농심 신라면 5개입 (600g) | UNPARSED",
                "비타민 0.125g 30포 | UNPARSED",
                "3M 스카치브라이트 수세미 10개입 | UNPARSED"
            })
    @DisplayName("섞어 파는 세트와 규격이 애매한 판매글은 읽지 않는다")
    void excludesAmbiguousName(String listingName, ExcludedReason reason) {
        // when, then
        assertThat(ListingNameReader.read(listingName).excludedReason()).isEqualTo(reason);
    }
}
