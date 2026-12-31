package com.ganeum.source.online;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

final class WordFile {

    private WordFile() {}

    static List<List<String>> read(String path) {
        try (InputStream file = WordFile.class.getResourceAsStream(path)) {
            return new String(file.readAllBytes(), StandardCharsets.UTF_8)
                    .lines()
                    .filter(line -> !line.startsWith("#"))
                    .map(line -> Arrays.stream(line.split(","))
                            .map(ListingNameReader::clean)
                            // 빈 낱말은 모든 판매글에 들어 있는 것으로 읽힌다.
                            .filter(word -> !word.isEmpty())
                            .toList())
                    .toList();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
