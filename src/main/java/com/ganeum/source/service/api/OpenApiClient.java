package com.ganeum.source.service.api;

import com.ganeum.source.service.SourceException;
import com.ganeum.source.service.SourceUnavailableException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

public class OpenApiClient {

    private static final int MAX_RETRIES = 3;
    private static final double RETRY_DELAY_MULTIPLIER = 3;

    // 공공데이터포털은 거절한 이유를 상태 코드가 아니라 본문에 적는다.
    private static final Pattern REJECTED_REASON = Pattern.compile("returnReasonCode\\W+(\\d+)");
    private static final String DAILY_LIMIT_EXCEEDED = "22";
    private static final String RATE_LIMIT_EXCEEDED = "23";
    private static final String GATEWAY_ERROR = "04";
    private static final String GATEWAY_TIMEOUT = "05";

    private final String sourceName;
    private final String baseUrl;
    private final RestClient restClient;
    private final RequestPacer requestPacer;
    private final RetryTemplate retryTemplate;

    public OpenApiClient(
            String sourceName, String baseUrl, Duration timeout, Duration requestInterval, Duration retryDelay) {
        this.sourceName = sourceName;
        this.baseUrl = baseUrl;
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(timeout).build());
        requestFactory.setReadTimeout(timeout);
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
        this.requestPacer = new RequestPacer(requestInterval);
        this.retryTemplate = new RetryTemplate(RetryPolicy.builder()
                .includes(SourceUnavailableException.class)
                .maxRetries(MAX_RETRIES)
                .delay(retryDelay)
                .multiplier(RETRY_DELAY_MULTIPLIER)
                .build());
    }

    public byte[] get(String path, Map<String, ?> credentials, Map<String, ?> conditions) {
        URI uri = URI.create(baseUrl + path + "?" + encode(credentials) + "&" + encode(conditions));
        return retryTemplate.invoke(() -> getOnce(uri));
    }

    private byte[] getOnce(URI uri) {
        requestPacer.waitForTurn();
        Response response;
        try {
            response = restClient
                    .get()
                    .uri(uri)
                    .exchange((request, clientResponse) -> new Response(
                            clientResponse.getStatusCode(),
                            clientResponse.getBody().readAllBytes()));
        } catch (ResourceAccessException exception) {
            throw new SourceUnavailableException(sourceName + " 서버가 응답하지 않아요", exception);
        }
        checkRejected(response);
        return response.body();
    }

    private void checkRejected(Response response) {
        Matcher rejectedReason = REJECTED_REASON.matcher(response.beginning());
        if (rejectedReason.find()) {
            throw rejected(rejectedReason.group(1));
        }
        if (response.status().is5xxServerError()) {
            throw new SourceUnavailableException(
                    sourceName + " 서버 오류: HTTP " + response.status().value());
        }
        if (!response.status().is2xxSuccessful()) {
            throw new SourceException(
                    sourceName + "에서 요청을 거절했어요: HTTP " + response.status().value());
        }
    }

    private SourceException rejected(String reasonCode) {
        return switch (reasonCode) {
            case DAILY_LIMIT_EXCEEDED -> new SourceException(sourceName + "의 하루 호출 한도를 넘었어요");
            case GATEWAY_ERROR, GATEWAY_TIMEOUT ->
                new SourceUnavailableException(sourceName + " 서버가 응답하지 않아요: 코드 " + reasonCode);
            case RATE_LIMIT_EXCEEDED -> new SourceUnavailableException(sourceName + "의 초당 호출 한도를 넘었어요");
            default -> new SourceException(sourceName + "에서 요청을 거절했어요: 코드 " + reasonCode);
        };
    }

    private static String encode(Map<String, ?> queryParams) {
        return queryParams.entrySet().stream()
                .map(queryParam -> encode(queryParam.getKey()) + "="
                        + encode(queryParam.getValue().toString()))
                .collect(Collectors.joining("&"));
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private record Response(HttpStatusCode status, byte[] body) {

        private static final int BEGINNING_LENGTH = 1000;

        String beginning() {
            return new String(body, 0, Math.min(body.length, BEGINNING_LENGTH), StandardCharsets.UTF_8);
        }
    }
}
