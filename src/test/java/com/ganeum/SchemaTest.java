package com.ganeum;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/** Flyway가 실제 MySQL에 적용한 스키마가 「DB 테이블 설계」의 규칙을 지키는지 본다. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class SchemaTest {

    @Autowired
    JdbcClient jdbcClient;

    // 외래키는 문서와 ERD용 SQL에만 두고 DB에는 걸지 않는다(11-26 결정).
    @Test
    void migrationsCreateNoForeignKeys() {
        Integer foreignKeys = jdbcClient
                .sql("select count(*) from information_schema.referential_constraints"
                        + " where constraint_schema = database()")
                .query(Integer.class)
                .single();

        assertThat(foreignKeys).isZero();
    }

    // 서버가 온라인에서 등록하는 상품은 1,000,000부터 번호를 받아 카탈로그 번호와 겹치지 않는다(11-25 결정).
    @Test
    @Transactional
    void onlineProductsStartAtOneMillion() {
        jdbcClient
                .sql("insert into product (item_id, origin, name, clean_name, spec_label, created_at)"
                        + " values (115, 'ONLINE', '삼양 불닭볶음면 140g×5', '삼양불닭볶음면', '140g×5개', now(3))")
                .update();

        Long id = jdbcClient
                .sql("select max(id) from product where origin = 'ONLINE'")
                .query(Long.class)
                .single();

        assertThat(id).isGreaterThanOrEqualTo(1_000_000L);
    }
}
