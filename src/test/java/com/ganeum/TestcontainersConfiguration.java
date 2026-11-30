package com.ganeum;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

/** 테스트에서는 Docker Compose 지원이 꺼져 있어서, 서버를 띄우는 테스트가 쓸 MySQL을 따로 띄운다. */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    // compose.yaml과 같은 이미지.
    @Bean
    @ServiceConnection
    MySQLContainer mysqlContainer() {
        return new MySQLContainer(DockerImageName.parse("mysql:8.4"));
    }
}
