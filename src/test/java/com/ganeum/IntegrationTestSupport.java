package com.ganeum;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.global.jooq.DefaultSchema;
import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.util.FileSystemUtils;

// 하위 클래스에서 @MockitoBean 등으로 스프링 설정을 바꾸면 MySQL 컨테이너가 하나 더 뜬다.
@SpringBootTest(
        properties = {
            "ganeum.jwt-secret=" + IntegrationTestSupport.JWT_SECRET,
            "ganeum.kakao.app-id=" + IntegrationTestSupport.KAKAO_APP_ID,
            "ganeum.google.client-ids=" + IntegrationTestSupport.GOOGLE_CLIENT_ID,
            "ganeum.admin.account-ids=" + IntegrationTestSupport.ADMIN_ID,
            "ganeum.data-go-kr.service-key=" + IntegrationTestSupport.DATA_GO_KR_SERVICE_KEY,
            "ganeum.data-go-kr.retry-delay=0ms",
            "ganeum.chamgagyeok.request-interval=0ms",
            "ganeum.kamis.request-interval=0ms",
            "ganeum.online.request-interval=0ms"
        })
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTestSupport {

    protected static final String JWT_SECRET = "ganeum-test-jwt-secret-at-least-32-bytes";
    protected static final long KAKAO_APP_ID = 1234L;
    protected static final long ADMIN_ID = 9001L;
    protected static final String DATA_GO_KR_SERVICE_KEY = "test+key/with=symbols";
    protected static final String GOOGLE_CLIENT_ID = "ganeum.apps.googleusercontent.com";
    // 서버가 받은 공개 키를 계속 가지고 있으므로, 테스트마다 키를 새로 만들면 서명이 맞지 않는다.
    protected static final IdTokenIssuer ID_TOKENS = new IdTokenIssuer();
    protected static final SocialApiStub SOCIAL_API = new SocialApiStub();
    protected static final SourceApiStub SOURCE_API = new SourceApiStub();

    protected static final Path RAW_FILE_DIRECTORY = createRawFileDirectory();

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected DSLContext dslContext;

    @DynamicPropertySource
    static void useSocialApiStub(DynamicPropertyRegistry registry) {
        registry.add("ganeum.kakao.base-url", SOCIAL_API::baseUrl);
        registry.add("ganeum.google.jwk-set-uri", () -> SOCIAL_API.baseUrl() + SocialApiStub.GOOGLE_JWK_SET);
        registry.add("ganeum.apple.jwk-set-uri", () -> SOCIAL_API.baseUrl() + SocialApiStub.APPLE_JWK_SET);
    }

    @DynamicPropertySource
    static void useSourceApiStub(DynamicPropertyRegistry registry) {
        registry.add("ganeum.chamgagyeok.base-url", SOURCE_API::baseUrl);
        registry.add("ganeum.kamis.base-url", () -> SOURCE_API.baseUrl() + "/kamis");
        registry.add("ganeum.kosis.base-url", () -> SOURCE_API.baseUrl() + "/kosis");
        registry.add("ganeum.online.base-url", () -> SOURCE_API.baseUrl() + "/online");
        registry.add("ganeum.raw-file-store.directory", RAW_FILE_DIRECTORY::toString);
    }

    @BeforeEach
    void resetExternalApis() {
        SOCIAL_API.reset();
        SOURCE_API.reset();
    }

    @BeforeEach
    protected void cleanRawFiles() throws IOException {
        FileSystemUtils.deleteRecursively(RAW_FILE_DIRECTORY);
    }

    private static Path createRawFileDirectory() {
        try {
            return Files.createTempDirectory("ganeum-raw-");
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    @BeforeEach
    void cleanDatabase() {
        DefaultSchema.DEFAULT_SCHEMA
                .getTables()
                .forEach(table -> dslContext.deleteFrom(table).execute());
    }

    protected String issueGuestToken() throws Exception {
        String responseBody = mockMvc.perform(post("/api/v1/auth/guest")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deviceId\": \"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(responseBody, "$.data.guestToken");
    }

    protected static List<MockHttpServletResponse> sendAtTheSameTime(int requestCount, Callable<ResultActions> request)
            throws Exception {
        return sendAtTheSameTime(Collections.nCopies(requestCount, request));
    }

    protected static List<MockHttpServletResponse> sendAtTheSameTime(List<Callable<ResultActions>> requests)
            throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<MockHttpServletResponse>> pendingResponses = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(requests.size())) {
            for (Callable<ResultActions> request : requests) {
                pendingResponses.add(executor.submit(() -> {
                    start.await();
                    return request.call().andReturn().getResponse();
                }));
            }
            start.countDown();
        }
        List<MockHttpServletResponse> responses = new ArrayList<>();
        for (Future<MockHttpServletResponse> pendingResponse : pendingResponses) {
            responses.add(pendingResponse.get());
        }
        return responses;
    }
}
