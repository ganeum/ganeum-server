package com.ganeum.source.service.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ganeum.SourceApiStub;
import com.ganeum.SourceApiStub.StubbedResponse;
import com.ganeum.source.service.SourceException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OpenApiClientTest {

    static final Map<String, String> CREDENTIALS = Map.of("serviceKey", "secret+key==");

    final SourceApiStub sourceApi = new SourceApiStub();

    @Test
    @DisplayName("서비스 키의 특수 문자와 조건을 그대로 전달한다")
    void sendsKeyAndConditions() {
        // given
        sourceApi.respond("/prices", "가격");

        // when
        byte[] responseBody = client(Duration.ZERO).get("/prices", CREDENTIALS, Map.of("cond[date::GTE]", "20261228"));

        // then
        assertThat(new String(responseBody, StandardCharsets.UTF_8)).isEqualTo("가격");
        assertThat(sourceApi.receivedRequests().getFirst().query())
                .containsEntry("serviceKey", "secret+key==")
                .containsEntry("cond[date::GTE]", "20261228");
    }

    @ParameterizedTest
    @CsvSource({
        "503, ''",
        "429, <returnReasonCode>23</returnReasonCode>",
        "200, <returnReasonCode>04</returnReasonCode>"
    })
    @DisplayName("잠깐의 장애와 초당 한도 초과는 다시 시도한다")
    void retriesTemporaryFailure(int status, String responseBody) {
        // given
        AtomicInteger callCount = new AtomicInteger();
        sourceApi.respond("/prices", query -> {
            if (callCount.incrementAndGet() < 3) {
                return new StubbedResponse(status, responseBody);
            }
            return new StubbedResponse(200, "가격");
        });

        // when
        byte[] received = client(Duration.ZERO).get("/prices", CREDENTIALS, Map.of());

        // then
        assertThat(new String(received, StandardCharsets.UTF_8)).isEqualTo("가격");
        assertThat(callCount).hasValue(3);
    }

    @ParameterizedTest
    @CsvSource({
        "200, <returnReasonCode>22</returnReasonCode>, 하루 호출 한도",
        "403, '{\"returnReasonCode\": \"30\"}', 코드 30",
        "404, '', HTTP 404"
    })
    @DisplayName("다시 불러도 소용없는 거절은 한 번만 부르고, 이유에 서비스 키를 넣지 않는다")
    void doesNotRetryRejection(int status, String responseBody, String reason) {
        // given
        sourceApi.respond("/prices", query -> new StubbedResponse(status, responseBody));

        // when, then
        assertThatThrownBy(() -> client(Duration.ZERO).get("/prices", CREDENTIALS, Map.of()))
                .isInstanceOf(SourceException.class)
                .hasMessageContaining(reason)
                .hasMessageNotContaining("secret");
        assertThat(sourceApi.receivedRequests()).hasSize(1);
    }

    @Test
    @DisplayName("호출 사이에 정해진 간격을 둔다")
    void keepsIntervalBetweenCalls() {
        // given
        sourceApi.respond("/prices", "가격");
        OpenApiClient client = client(Duration.ofMillis(60));
        long startedAt = System.nanoTime();

        // when
        client.get("/prices", CREDENTIALS, Map.of());
        client.get("/prices", CREDENTIALS, Map.of());
        client.get("/prices", CREDENTIALS, Map.of());

        // then
        assertThat(Duration.ofNanos(System.nanoTime() - startedAt)).isGreaterThanOrEqualTo(Duration.ofMillis(120));
    }

    private OpenApiClient client(Duration requestInterval) {
        return new OpenApiClient("출처", sourceApi.baseUrl(), Duration.ofSeconds(5), requestInterval, Duration.ZERO);
    }
}
