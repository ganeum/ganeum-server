package com.ganeum.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

// 카탈로그 엔티티는 다음 카드에서 만들어서, V2__catalog.sql이 정한 규칙을 SQL로 확인한다.
class CatalogSchemaTest extends IntegrationTestSupport {

    @Autowired
    JdbcClient jdbcClient;

    @Test
    void catalogProductKeepsItsNumberAndOnlineProductStartsAtOneMillion() {
        jdbcClient
                .sql("insert into product (id, item_id, origin, source_key, name, clean_name, spec_label, created_at)"
                        + " values (1395, 94, 'CATALOG', '참가격:1395', '콩나물(380g)', '콩나물', '380g', now(3))")
                .update();
        jdbcClient
                .sql("insert into product (item_id, origin, name, clean_name, spec_label, created_at)"
                        + " values (94, 'ONLINE', '콩나물 300g', '콩나물', '300g', now(3))")
                .update();

        Long onlineId = jdbcClient
                .sql("select id from product where origin = 'ONLINE'")
                .query(Long.class)
                .single();
        assertThat(onlineId).isGreaterThanOrEqualTo(1_000_000L);
    }
}
