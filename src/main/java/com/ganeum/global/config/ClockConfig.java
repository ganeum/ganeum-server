package com.ganeum.global.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// 테스트에서 시각을 고정하기 위해 기기의 시각으로 고정시키는 clock을 빈에 등록시킨다
@Configuration
public class ClockConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
