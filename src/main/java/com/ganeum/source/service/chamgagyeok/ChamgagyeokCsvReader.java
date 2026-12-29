package com.ganeum.source.service.chamgagyeok;

import com.ganeum.source.service.SourceException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

/** 연도에 따라 칸의 순서와 이름, 문자 인코딩이 다르다. */
class ChamgagyeokCsvReader {

    private static final Charset KOREAN_WINDOWS = Charset.forName("MS949");
    private static final String BYTE_ORDER_MARK = "\uFEFF";
    private static final String PRODUCT_NAME = "상품명";
    private static final List<String> PLUS_ONE_COLUMNS = List.of("1+1", "원플러스원", "행사상품(1+1)");
    private static final String YES = "Y";

    private ChamgagyeokCsvReader() {}

    static void read(Path csvFile, Consumer<CsvPrice> consumer) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(csvFile, detectCharset(csvFile));
                CSVParser parser = CSVFormat.DEFAULT.parse(reader)) {
            Columns columns = null;
            for (CSVRecord line : parser) {
                if (columns == null) {
                    columns = Columns.of(line);
                } else {
                    consumer.accept(toPrice(line, columns));
                }
            }
        }
    }

    private static Charset detectCharset(Path csvFile) throws IOException {
        try (InputStream content = Files.newInputStream(csvFile)) {
            String beginning = new String(content.readNBytes(200), StandardCharsets.UTF_8);
            if (beginning.contains(PRODUCT_NAME)) {
                return StandardCharsets.UTF_8;
            }
            return KOREAN_WINDOWS;
        }
    }

    private static CsvPrice toPrice(CSVRecord line, Columns columns) {
        try {
            return new CsvPrice(
                    line.get(columns.productName()).strip(),
                    line.get(columns.storeName()).strip(),
                    LocalDate.parse(line.get(columns.surveyDate())),
                    Integer.parseInt(line.get(columns.price())),
                    YES.equals(line.get(columns.discounted())),
                    YES.equals(line.get(columns.plusOne())));
        } catch (NumberFormatException | DateTimeParseException | ArrayIndexOutOfBoundsException exception) {
            throw new SourceException("CSV의 " + line.getRecordNumber() + "번째 줄을 읽을 수 없어요", exception);
        }
    }

    record CsvPrice(
            String productName,
            String storeName,
            LocalDate surveyDate,
            int price,
            boolean discounted,
            boolean plusOne) {}

    private record Columns(int productName, int storeName, int surveyDate, int price, int discounted, int plusOne) {

        static Columns of(CSVRecord header) {
            List<String> names = header.stream()
                    .map(name -> name.replace(BYTE_ORDER_MARK, "").replace(" ", ""))
                    .toList();
            return new Columns(
                    find(names, PRODUCT_NAME::equals, PRODUCT_NAME),
                    find(names, "판매업소"::equals, "판매업소"),
                    find(names, "조사일"::equals, "조사일"),
                    find(names, "판매가격"::equals, "판매가격"),
                    // 2018년 9월 파일만 「세일여부 1+1」로 적혀 있다.
                    find(names, name -> name.startsWith("세일여부"), "세일여부"),
                    find(names, PLUS_ONE_COLUMNS::contains, "1+1"));
        }

        private static int find(List<String> names, Predicate<String> condition, String columnName) {
            for (int index = 0; index < names.size(); index++) {
                if (condition.test(names.get(index))) {
                    return index;
                }
            }
            throw new SourceException("CSV에 " + columnName + " 칸이 없어요");
        }
    }
}
