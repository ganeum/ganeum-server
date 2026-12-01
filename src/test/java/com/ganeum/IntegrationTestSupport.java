package com.ganeum;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 서버 전체를 띄우는 통합 테스트의 부모 클래스
 * 상속하면 스프링 컨텍스트가 캐시되어 MySQL 컨테이너도 한 번만 뜬다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTestSupport {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbcClient;

    // 컨테이너를 함께 쓰므로 테스트마다 모든 테이블을 비운다
    @BeforeEach
    void cleanDatabase() {
        List<String> tables = jdbcClient
                .sql("select table_name from information_schema.tables"
                        + " where table_schema = database() and table_type = 'BASE TABLE'"
                        + " and table_name <> 'flyway_schema_history'")
                .query(String.class)
                .list();
        tables.forEach(table -> jdbcClient.sql("delete from `" + table + "`").update());
    }
}
