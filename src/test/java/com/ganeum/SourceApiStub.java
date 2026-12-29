package com.ganeum;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class SourceApiStub {

    private final Map<String, Function<Map<String, String>, StubbedResponse>> responses = new ConcurrentHashMap<>();
    private final List<ReceivedRequest> receivedRequests = new CopyOnWriteArrayList<>();
    private final HttpServer server;

    public SourceApiStub() {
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

    public void respond(String path, String responseBody) {
        respond(path, query -> new StubbedResponse(200, responseBody));
    }

    public void respond(String path, Function<Map<String, String>, StubbedResponse> response) {
        responses.put(path, response);
    }

    public List<ReceivedRequest> receivedRequests() {
        return List.copyOf(receivedRequests);
    }

    public void reset() {
        responses.clear();
        receivedRequests.clear();
    }

    private void answer(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getPath();
            Map<String, String> query = readQuery(exchange.getRequestURI().getRawQuery());
            receivedRequests.add(new ReceivedRequest(path, query));
            StubbedResponse response = responses
                    .getOrDefault(path, unused -> new StubbedResponse(404, ""))
                    .apply(query);
            byte[] responseBody = response.body().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(response.status(), responseBody.length);
            exchange.getResponseBody().write(responseBody);
        }
    }

    private static Map<String, String> readQuery(String rawQuery) {
        return Arrays.stream(rawQuery.split("&"))
                .filter(queryParam -> queryParam.contains("="))
                .map(queryParam -> queryParam.split("=", 2))
                .collect(Collectors.toMap(
                        nameAndValue -> URLDecoder.decode(nameAndValue[0], StandardCharsets.UTF_8),
                        nameAndValue -> URLDecoder.decode(nameAndValue[1], StandardCharsets.UTF_8)));
    }

    public record StubbedResponse(int status, String body) {}

    public record ReceivedRequest(String path, Map<String, String> query) {}
}
