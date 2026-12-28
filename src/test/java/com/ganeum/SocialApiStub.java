package com.ganeum;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/** 소셜 로그인 제공자 대신 응답하는 HTTP 서버. 정하지 않은 경로는 404로 답한다. */
public final class SocialApiStub {

    public static final String KAKAO_TOKEN_INFO = "/v1/user/access_token_info";
    public static final String KAKAO_USER_INFO = "/v2/user/me";
    public static final String GOOGLE_JWK_SET = "/google/certs";
    public static final String APPLE_JWK_SET = "/apple/keys";

    private final Map<String, StubbedResponse> responses = new ConcurrentHashMap<>();
    private final List<ReceivedRequest> receivedRequests = new CopyOnWriteArrayList<>();
    private final HttpServer server;

    public SocialApiStub() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/", this::answer);
        server.start();
    }

    public String baseUrl() {
        return "http://" + server.getAddress().getHostString() + ":"
                + server.getAddress().getPort();
    }

    public void respond(String path, int status, String responseBody) {
        respondAfter(Duration.ZERO, path, status, responseBody);
    }

    public void respondAfter(Duration delay, String path, int status, String responseBody) {
        responses.put(path, new StubbedResponse(delay, status, responseBody));
    }

    public List<ReceivedRequest> receivedRequests() {
        return List.copyOf(receivedRequests);
    }

    public void reset() {
        responses.clear();
        receivedRequests.clear();
    }

    public void stop() {
        server.stop(0);
    }

    private void answer(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        receivedRequests.add(new ReceivedRequest(
                path,
                exchange.getRequestURI().getQuery(),
                exchange.getRequestHeaders().getFirst("Authorization")));
        StubbedResponse response = responses.getOrDefault(path, new StubbedResponse(Duration.ZERO, 404, "{}"));
        try (exchange) {
            Thread.sleep(response.delay());
            byte[] responseBody = response.body().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json;charset=UTF-8");
            exchange.sendResponseHeaders(response.status(), responseBody.length);
            exchange.getResponseBody().write(responseBody);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    public record ReceivedRequest(String path, String query, String authorization) {}

    private record StubbedResponse(Duration delay, int status, String body) {}
}
