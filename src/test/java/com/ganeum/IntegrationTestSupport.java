package com.ganeum;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.global.jooq.DefaultSchema;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

// 상속하면 스프링 컨텍스트가 캐시되어 MySQL 컨테이너도 한 번만 뜬다.
@SpringBootTest(
        properties = {
            "ganeum.jwt-secret=" + IntegrationTestSupport.JWT_SECRET,
            "ganeum.kakao.app-id=" + IntegrationTestSupport.KAKAO_APP_ID
        })
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTestSupport {

    protected static final String JWT_SECRET = "ganeum-test-jwt-secret-at-least-32-bytes";
    protected static final long KAKAO_APP_ID = 1234L;
    protected static final KakaoApiStub KAKAO_API = new KakaoApiStub();

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected DSLContext dslContext;

    @DynamicPropertySource
    static void useKakaoApiStub(DynamicPropertyRegistry registry) {
        registry.add("ganeum.kakao.base-url", KAKAO_API::baseUrl);
    }

    @BeforeEach
    void resetKakaoApi() {
        KAKAO_API.reset();
    }

    // 컨테이너를 함께 쓰므로 테스트마다 모든 테이블을 비운다.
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
}
