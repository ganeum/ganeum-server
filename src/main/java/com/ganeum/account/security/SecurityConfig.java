package com.ganeum.account.security;

import com.ganeum.account.service.GuestTokenService;
import com.ganeum.global.error.SecurityErrorHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final GuestTokenService guestTokenService;
    private final SecurityErrorHandler securityErrorHandler;

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                // 토큰으로만 인증하는 API라 세션·쿠키·폼 로그인을 쓰지 않는다.
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 로그인·가입·토큰 받기·갱신·로그아웃(AUTH)은 토큰 없이 부른다.
                        .requestMatchers("/api/v1/auth/**", "/actuator/health")
                        .permitAll()
                        // 회원 전용 API. 회원 전용 API를 만들 때마다 여기에 더한다.
                        .requestMatchers("/api/v1/users/**")
                        .hasRole("MEMBER")
                        .anyRequest()
                        .authenticated())
                // 필터에서 막힌 요청은 SecurityErrorHandler가 GlobalExceptionHandler로 넘겨 ProblemDetail로 응답한다.
                .exceptionHandling(errors ->
                        errors.authenticationEntryPoint(securityErrorHandler).accessDeniedHandler(securityErrorHandler))
                .addFilterBefore(
                        new GuestTokenAuthenticationFilter(guestTokenService),
                        UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
