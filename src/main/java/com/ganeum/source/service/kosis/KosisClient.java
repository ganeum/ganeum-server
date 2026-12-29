package com.ganeum.source.service.kosis;

import com.ganeum.source.service.SourceException;
import com.ganeum.source.service.api.JsonRecords;
import com.ganeum.source.service.api.OpenApiClient;
import com.ganeum.source.service.api.SourceRecord;
import java.time.Duration;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
class KosisClient {

    private static final String STATISTICS_KOREA = "101";
    private static final String CONSUMER_PRICE_INDEX = "T";
    private static final String NATIONWIDE = "T10";
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyyMM");

    private final OpenApiClient openApiClient;
    private final JsonMapper jsonMapper;
    private final String tableId;
    private final String apiKey;

    KosisClient(
            @Value("${ganeum.kosis.base-url}") String baseUrl,
            @Value("${ganeum.kosis.timeout}") Duration timeout,
            @Value("${ganeum.data-go-kr.retry-delay}") Duration retryDelay,
            @Value("${ganeum.kosis.table-id}") String tableId,
            @Value("${ganeum.kosis.api-key}") String apiKey,
            JsonMapper jsonMapper) {
        this.openApiClient = new OpenApiClient("KOSIS", baseUrl, timeout, Duration.ZERO, retryDelay);
        this.tableId = tableId;
        this.apiKey = apiKey;
        this.jsonMapper = jsonMapper;
    }

    String tableId() {
        return tableId;
    }

    List<SourceRecord> getIndexes(YearMonth from, YearMonth to) {
        JsonNode response = parse(openApiClient.get(
                "/Param/statisticsParameterData.do",
                Map.of("apiKey", apiKey),
                Map.ofEntries(
                        Map.entry("method", "getList"),
                        Map.entry("format", "json"),
                        Map.entry("jsonVD", "Y"),
                        Map.entry("orgId", STATISTICS_KOREA),
                        Map.entry("tblId", tableId),
                        Map.entry("itmId", CONSUMER_PRICE_INDEX),
                        Map.entry("objL1", NATIONWIDE),
                        Map.entry("objL2", "ALL"),
                        Map.entry("prdSe", "M"),
                        Map.entry("startPrdDe", from.format(MONTH)),
                        Map.entry("endPrdDe", to.format(MONTH)))));
        if (!response.isArray()) {
            throw new SourceException(
                    "KOSIS가 오류로 답했어요: 코드 " + response.path("err").asString() + ", "
                            + response.path("errMsg").asString());
        }
        return JsonRecords.of(response);
    }

    private JsonNode parse(byte[] responseBody) {
        try {
            return jsonMapper.readTree(responseBody);
        } catch (JacksonException exception) {
            throw new SourceException("응답이 JSON이 아니에요", exception);
        }
    }
}
