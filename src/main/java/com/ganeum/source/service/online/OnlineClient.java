package com.ganeum.source.service.online;

import com.ganeum.source.service.SourceException;
import com.ganeum.source.service.api.OpenApiClient;
import com.ganeum.source.service.api.SourcePage;
import com.ganeum.source.service.api.SourceRecord;
import com.ganeum.source.service.api.XmlResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class OnlineClient {

    private static final int PAGE_SIZE = 1000;
    private static final String NO_DATA = "21";

    private final OpenApiClient openApiClient;
    private final String serviceKey;

    OnlineClient(
            @Value("${ganeum.online.base-url}") String baseUrl,
            @Value("${ganeum.online.timeout}") Duration timeout,
            @Value("${ganeum.online.request-interval}") Duration requestInterval,
            @Value("${ganeum.data-go-kr.retry-delay}") Duration retryDelay,
            @Value("${ganeum.data-go-kr.service-key}") String serviceKey) {
        this.openApiClient = new OpenApiClient("온라인 수집 가격", baseUrl, timeout, requestInterval, retryDelay);
        this.serviceKey = serviceKey;
    }

    // 전체 건수를 402라고 알려 주지만 245개만 와서 건수를 확인하지 않는다.
    List<OnlineItem> getItems() {
        List<OnlineItem> items =
                get("/getPriceItemList", Map.of("pageNo", 1, "numOfRows", PAGE_SIZE)).records().stream()
                        .map(record -> new OnlineItem(record.required("ic"), record.required("in")))
                        .toList();
        if (items.isEmpty()) {
            throw new SourceException("온라인 품목 목록이 비어 있어요");
        }
        return items;
    }

    void readPrices(OnlineItem item, LocalDate priceDate, Consumer<List<SourceRecord>> consumer) {
        SourcePage.readAll(pageNumber -> getPrices(item, priceDate, pageNumber), consumer);
    }

    private SourcePage getPrices(OnlineItem item, LocalDate priceDate, int pageNumber) {
        String date = priceDate.format(DateTimeFormatter.BASIC_ISO_DATE);
        XmlResponse response = get(
                "/getPriceInfo",
                Map.of(
                        "itemCode", item.code(),
                        "startDate", date,
                        "endDate", date,
                        "pageNo", pageNumber,
                        "numOfRows", PAGE_SIZE));
        if (NO_DATA.equals(response.fields().get("resultCode"))) {
            return new SourcePage(0, List.of());
        }
        return new SourcePage(
                Math.toIntExact(new SourceRecord(response.fields()).requiredLong("totalCount")), response.records());
    }

    // 성공한 응답에는 결과 코드가 없다.
    private XmlResponse get(String path, Map<String, ?> conditions) {
        XmlResponse response =
                XmlResponse.parse(openApiClient.get(path, Map.of("serviceKey", serviceKey), conditions), "item");
        String resultCode = response.fields().get("resultCode");
        if (resultCode != null && !resultCode.equals(NO_DATA)) {
            throw new SourceException("온라인 수집 가격이 오류로 답했어요: 코드 " + resultCode);
        }
        return response;
    }

    record OnlineItem(String code, String name) {}
}
