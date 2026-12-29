package com.ganeum.source.service.chamgagyeok;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ganeum.source.service.SourceException;
import com.ganeum.source.service.chamgagyeok.ChamgagyeokCsvReader.CsvPrice;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ChamgagyeokCsvReaderTest {

    static final CsvPrice PEANUT =
            new CsvPrice("머거본 볶음땅콩(300g)", "롯데슈퍼인후점", LocalDate.of(2026, 10, 9), 5390, true, false);

    @TempDir
    Path directory;

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "MS949 | '상품명,조사일,판매가격,판매업소,제조사,세일여부,원플러스원' | '머거본 볶음땅콩(300g),2026-10-09,5390,롯데슈퍼인후점,,Y,'",
                "UTF-8 | '\uFEFF상품명,조사일,판매가격,판매업소,제조사,세일여부,행사상품(1+1)' | '머거본 볶음땅콩(300g),2026-10-09,5390,롯데슈퍼인후점,,Y,N'",
                "UTF-8 | '상품명,제조사,세일여부,조사일,원 플러스 원,판매가격,판매업소' | '머거본 볶음땅콩(300g),,Y,2026-10-09,,5390,롯데슈퍼인후점'",
                "MS949 | '상품명,조사일,판매가격,판매업소,제조사,세일여부 1+1,1+1' | '머거본 볶음땅콩(300g),2026-10-09,5390,롯데슈퍼인후점,,Y,N'"
            })
    @DisplayName("연도마다 다른 칸 순서와 이름, 인코딩을 모두 읽는다")
    void readsEveryKnownFormat(String charset, String header, String line) throws IOException {
        // when
        List<CsvPrice> prices = read(charset, header, line);

        // then
        assertThat(prices).containsExactly(PEANUT);
    }

    @Test
    @DisplayName("필요한 칸이 없거나 값을 읽을 수 없으면 어디가 문제인지 알린다")
    void unreadableFileFails() {
        assertThatThrownBy(() -> read("UTF-8", "상품명,조사일", "땅콩,2026-10-09"))
                .isInstanceOf(SourceException.class)
                .hasMessageContaining("판매업소");
        assertThatThrownBy(() -> read("UTF-8", "상품명,조사일,판매가격,판매업소,세일여부,1+1", "땅콩,2026-10-09,오천원,이마트,N,N"))
                .isInstanceOf(SourceException.class)
                .hasMessageContaining("2번째 줄");
    }

    private List<CsvPrice> read(String charset, String header, String line) throws IOException {
        Path csvFile = Files.writeString(
                directory.resolve("prices.csv"), header + "\r\n" + line + "\r\n", Charset.forName(charset));
        List<CsvPrice> prices = new ArrayList<>();
        ChamgagyeokCsvReader.read(csvFile, prices::add);
        return prices;
    }
}
