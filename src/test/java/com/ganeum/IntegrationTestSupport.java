package com.ganeum;

import com.ganeum.global.jooq.DefaultSchema;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

// 상속하면 스프링 컨텍스트가 캐시되어 MySQL 컨테이너도 한 번만 뜬다.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTestSupport {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected DSLContext dslContext;

    // 컨테이너를 함께 쓰므로 테스트마다 모든 테이블을 비운다.
    @BeforeEach
    void cleanDatabase() {
        DefaultSchema.DEFAULT_SCHEMA
                .getTables()
                .forEach(table -> dslContext.deleteFrom(table).execute());
    }
}
