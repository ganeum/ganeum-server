package com.ganeum;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 서버 전체를 띄우는 통합 테스트의 부모 클래스. 모든 통합 테스트가 이 설정 하나만 쓰면
 * 스프링 컨텍스트가 캐시되어 MySQL 컨테이너도 한 번만 뜬다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTestSupport {

    @Autowired
    protected MockMvc mockMvc;
}
