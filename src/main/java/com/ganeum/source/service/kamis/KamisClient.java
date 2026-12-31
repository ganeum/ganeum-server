package com.ganeum.source.service.kamis;

import com.ganeum.source.service.SourceException;
import com.ganeum.source.service.api.JsonRecords;
import com.ganeum.source.service.api.OpenApiClient;
import com.ganeum.source.service.api.SourcePage;
import com.ganeum.source.service.api.SourceRecord;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
class KamisClient {

    private static final int PAGE_SIZE = 1000;

    private final OpenApiClient openApiClient;
    private final JsonMapper jsonMapper;
    private final String serviceKey;

    KamisClient(
            @Value("${ganeum.kamis.base-url}") String baseUrl,
            @Value("${ganeum.kamis.timeout}") Duration timeout,
            @Value("${ganeum.kamis.request-interval}") Duration requestInterval,
            @Value("${ganeum.data-go-kr.retry-delay}") Duration retryDelay,
            @Value("${ganeum.data-go-kr.service-key}") String serviceKey,
            JsonMapper jsonMapper) {
        this.openApiClient = new OpenApiClient("KAMIS", baseUrl, timeout, requestInterval, retryDelay);
        this.serviceKey = serviceKey;
        this.jsonMapper = jsonMapper;
    }

    int readPrices(LocalDate from, LocalDate to, Consumer<List<SourceRecord>> consumer) {
        return SourcePage.readAll(pageNumber -> getPrices(from, to, pageNumber), consumer);
    }

    private SourcePage getPrices(LocalDate from, LocalDate to, int pageNumber) {
        byte[] responseBody = openApiClient.get(
                "/price",
                Map.of("serviceKey", serviceKey),
                Map.of(
                        "returnType",
                        "json",
                        "pageNo",
                        pageNumber,
                        "numOfRows",
                        PAGE_SIZE,
                        "cond[exmn_ymd::GTE]",
                        from.format(DateTimeFormatter.BASIC_ISO_DATE),
                        "cond[exmn_ymd::LTE]",
                        to.format(DateTimeFormatter.BASIC_ISO_DATE)));
        JsonNode body = parse(responseBody).path("response").path("body");
        if (!body.path("totalCount").isNumber()) {
            throw new SourceException("응답 형식이 바뀌었어요: totalCount 값이 없어요");
        }
        return new SourcePage(
                body.path("totalCount").asInt(),
                JsonRecords.of(body.path("items").path("item")));
    }

    private JsonNode parse(byte[] responseBody) {
        try {
            return jsonMapper.readTree(responseBody);
        } catch (JacksonException exception) {
            throw new SourceException("응답이 JSON이 아니에요", exception);
        }
    }
}
