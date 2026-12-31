package com.ganeum.source.service.api;

import com.ganeum.source.service.SourceException;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntFunction;

public record SourcePage(int totalCount, List<SourceRecord> records) {

    public static int readAll(IntFunction<SourcePage> getPage, Consumer<List<SourceRecord>> consumer) {
        int receivedCount = 0;
        int pageNumber = 1;
        SourcePage page;
        do {
            page = getPage.apply(pageNumber);
            if (page.records().isEmpty() && receivedCount < page.totalCount()) {
                throw new SourceException(page.totalCount() + "건 가운데 " + receivedCount + "건만 왔어요");
            }
            consumer.accept(page.records());
            receivedCount += page.records().size();
            pageNumber++;
        } while (receivedCount < page.totalCount());
        return receivedCount;
    }
}
