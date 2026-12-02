package com.ganeum.account.security;

import com.ganeum.account.service.GuestTokenService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

// Authorization: Bearer gst_… 를 읽어 계정을 SecurityContext에 넣는다.
// 토큰이 없거나 틀려도 여기서 막지 않는다. 인증이 필요한 경로인지는 SecurityConfig가 판단해서 401을 낸다.
@RequiredArgsConstructor
public class GuestTokenAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final GuestTokenService guestTokenService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER)) {
            guestTokenService
                    .findAccountByValidToken(header.substring(BEARER.length()))
                    .ifPresent(account -> SecurityContextHolder.getContext()
                            .setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                                    account,
                                    null,
                                    List.of(new SimpleGrantedAuthority(
                                            "ROLE_" + account.role().name())))));
        }
        chain.doFilter(request, response);
    }
}
