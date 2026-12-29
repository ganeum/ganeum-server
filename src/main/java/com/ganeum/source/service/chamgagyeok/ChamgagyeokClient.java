package com.ganeum.source.service.chamgagyeok;

import com.ganeum.source.service.SourceException;
import com.ganeum.source.service.api.OpenApiClient;
import com.ganeum.source.service.api.SourceRecord;
import com.ganeum.source.service.api.XmlResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class ChamgagyeokClient {

    private static final String SUCCESS = "00";
    // 응답에 전체 건수가 없어서, 이만큼 꽉 차서 오면 잘린 것으로 본다.
    private static final int MAX_PRICE_ROWS = 2000;

    private final OpenApiClient openApiClient;
    private final String serviceKey;

    ChamgagyeokClient(
            @Value("${ganeum.chamgagyeok.base-url}") String baseUrl,
            @Value("${ganeum.chamgagyeok.timeout}") Duration timeout,
            @Value("${ganeum.chamgagyeok.request-interval}") Duration requestInterval,
            @Value("${ganeum.data-go-kr.retry-delay}") Duration retryDelay,
            @Value("${ganeum.data-go-kr.service-key}") String serviceKey) {
        this.openApiClient = new OpenApiClient("참가격", baseUrl, timeout, requestInterval, retryDelay);
        this.serviceKey = serviceKey;
    }

    List<SourceRecord> getProducts() {
        return get("/getProductInfoSvc.do", Map.of(), "item");
    }

    List<SourceRecord> getStores() {
        return get("/getStoreInfoSvc.do", Map.of(), "iros.openapi.service.vo.entpInfoVO");
    }

    List<SourceRecord> getPrices(LocalDate surveyDate, long goodId) {
        // 이 주소는 끝에 .do를 붙이면 없는 서비스라고 답한다.
        List<SourceRecord> prices = get(
                "/getProductPriceInfoSvc",
                Map.of(
                        "goodInspectDay", surveyDate.format(DateTimeFormatter.BASIC_ISO_DATE),
                        "goodId", goodId,
                        "numOfRows", MAX_PRICE_ROWS),
                "iros.openapi.service.vo.goodPriceVO");
        if (prices.size() == MAX_PRICE_ROWS) {
            throw new SourceException("상품 " + goodId + "의 가격이 잘려서 왔어요");
        }
        return prices;
    }

    private List<SourceRecord> get(String path, Map<String, ?> conditions, String recordTag) {
        XmlResponse response =
                XmlResponse.parse(openApiClient.get(path, Map.of("serviceKey", serviceKey), conditions), recordTag);
        String resultCode = response.fields().get("resultCode");
        if (!SUCCESS.equals(resultCode)) {
            throw new SourceException("참가격이 오류로 답했어요: 코드 " + resultCode);
        }
        return response.records();
    }
}
