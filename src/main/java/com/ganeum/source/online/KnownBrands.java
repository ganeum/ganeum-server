package com.ganeum.source.online;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

final class KnownBrands {

    private static final String BRAND_FILE_PATH = "/online-brands.txt";
    private static final List<List<String>> BRANDS = readFile();

    private KnownBrands() {}

    static long countIn(String cleanName) {
        return BRANDS.stream()
                .filter(brandNames -> brandNames.stream().anyMatch(cleanName::contains))
                .count();
    }

    static boolean isMakerOf(String name, String productCleanName) {
        List<List<String>> productBrands = BRANDS.stream()
                .filter(brandNames -> brandNames.stream().anyMatch(productCleanName::contains))
                .toList();
        if (productBrands.isEmpty()) {
            return isMakerIn(BRANDS, name);
        }
        return isMakerIn(productBrands, name);
    }

    private static boolean isMakerIn(List<List<String>> brands, String name) {
        return brands.stream().anyMatch(brandNames -> brandNames.getFirst().equals(name));
    }

    private static List<List<String>> readFile() {
        try (InputStream file = KnownBrands.class.getResourceAsStream(BRAND_FILE_PATH)) {
            return new String(file.readAllBytes(), StandardCharsets.UTF_8)
                    .lines()
                    .filter(line -> !line.startsWith("#"))
                    .map(line -> Arrays.stream(line.split(","))
                            .map(ListingNameReader::clean)
                            // 빈 이름은 모든 판매글에 들어 있는 것으로 읽힌다.
                            .filter(brandName -> !brandName.isEmpty())
                            .toList())
                    .toList();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
