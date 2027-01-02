package com.ganeum.source.service.online;

import com.ganeum.source.service.SourceException;
import com.ganeum.source.service.api.SourceRecord;
import com.ganeum.source.service.online.OnlineClient.OnlineItem;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.function.Consumer;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;

/** 나중에 다시 처리할 수 있게 출처가 보낸 칸을 모두 적는다. */
final class OnlineRawFile {

    private static final CSVFormat FORMAT = CSVFormat.DEFAULT
            .builder()
            .setHeader("ic", "in", "pi", "pn", "sp", "dp", "bp", "sd")
            .setSkipHeaderRecord(true)
            .get();

    private OnlineRawFile() {}

    static Writer create(Path file, LocalDate priceDate) throws IOException {
        return new Writer(file, priceDate);
    }

    static void read(Path file, Consumer<OnlinePrice> consumer) throws IOException {
        try (CSVParser parser = FORMAT.parse(
                new InputStreamReader(new GZIPInputStream(Files.newInputStream(file)), StandardCharsets.UTF_8))) {
            for (CSVRecord line : parser) {
                consumer.accept(toPrice(line));
            }
        }
    }

    private static OnlinePrice toPrice(CSVRecord line) {
        return new OnlinePrice(
                line.get("ic"),
                Long.parseLong(line.get("pi")),
                line.get("pn"),
                Long.parseLong(line.get("sp")),
                Long.parseLong(line.get("dp")));
    }

    record OnlinePrice(String itemCode, long pi, String name, long salePrice, long discountPrice) {

        // online_listing.name의 길이
        private static final int MAX_NAME_LENGTH = 300;

        boolean isStorable() {
            return name.length() <= MAX_NAME_LENGTH && salePrice > 0 && isPrice(salePrice) && isPrice(discountPrice);
        }

        private static boolean isPrice(long value) {
            return value >= 0 && value <= Integer.MAX_VALUE;
        }
    }

    static final class Writer implements AutoCloseable {

        private final CSVPrinter printer;
        private final LocalDate priceDate;
        private int writtenCount;

        private Writer(Path file, LocalDate priceDate) throws IOException {
            this.priceDate = priceDate;
            printer = CSVFormat.DEFAULT
                    .builder()
                    .setHeader(FORMAT.getHeader())
                    .get()
                    .print(new OutputStreamWriter(
                            new GZIPOutputStream(Files.newOutputStream(file)), StandardCharsets.UTF_8));
        }

        // 읽을 수 없는 원본을 보관하면 다음 수집도 그 원본을 읽다가 계속 실패한다.
        void write(OnlineItem item, SourceRecord record) throws IOException {
            if (!record.required("sd").equals(priceDate.toString())) {
                throw new SourceException(priceDate + " 가격을 불렀는데 " + record.required("sd") + " 가격이 왔어요");
            }
            printer.printRecord(
                    item.code(),
                    item.name(),
                    record.requiredLong("pi"),
                    record.required("pn"),
                    record.requiredLong("sp"),
                    record.requiredLong("dp"),
                    record.optional("bp"),
                    priceDate);
            writtenCount++;
        }

        int writtenCount() {
            return writtenCount;
        }

        @Override
        public void close() throws IOException {
            printer.close();
        }
    }
}
