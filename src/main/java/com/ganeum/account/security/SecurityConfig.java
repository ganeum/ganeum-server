package com.ganeum.account.security;

import com.ganeum.account.service.AccessTokenService;
import com.ganeum.account.service.GuestTokenService;
import com.ganeum.global.error.SecurityErrorHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final GuestTokenService guestTokenService;
    private final AccessTokenService accessTokenService;
    private final AdminAccounts adminAccounts;
    private final SecurityErrorHandler securityErrorHandler;

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                // 쿠키로 인증하게 바꾸면 다시 켜야 한다.
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 먼저 맞는 규칙이 적용되므로, 아래의 /api/v1/auth/**보다 앞에 두어야 한다.
                        .requestMatchers("/api/v1/auth/logout")
                        .hasRole("MEMBER")
                        .requestMatchers("/api/v1/auth/**", "/actuator/health")
                        .permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/price-checks", "/api/v1/price-checks/choices")
                        .authenticated()
                        .requestMatchers("/api/v1/price-checks/**")
                        .hasRole("MEMBER")
                        // 여기에 없는 경로는 비회원도 부를 수 있다. 회원 전용 API는 반드시 더한다.
                        .requestMatchers("/api/v1/users/**", "/api/v1/bookmarks/**")
                        .hasRole("MEMBER")
                        .requestMatchers("/api/v1/admin/**")
                        .hasRole("ADMIN")
                        .anyRequest()
                        .authenticated())
                .exceptionHandling(errors ->
                        errors.authenticationEntryPoint(securityErrorHandler).accessDeniedHandler(securityErrorHandler))
                .addFilterBefore(
                        new TokenAuthenticationFilter(
                                guestTokenService, accessTokenService, adminAccounts, securityErrorHandler),
                        UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
