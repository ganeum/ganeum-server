package com.ganeum.source.service.api;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

public final class JsonRecords {

    private JsonRecords() {}

    public static List<SourceRecord> of(JsonNode items) {
        return items.valueStream().map(JsonRecords::toRecord).toList();
    }

    private static SourceRecord toRecord(JsonNode item) {
        Map<String, String> values = new HashMap<>();
        item.forEachEntry((name, value) -> {
            if (!value.isNull()) {
                values.put(name, value.asString());
            }
        });
        return new SourceRecord(values);
    }
}
