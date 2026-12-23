package com.ganeum.account.security;

import com.ganeum.account.LoginAccount;
import com.ganeum.account.service.AccessTokenService;
import com.ganeum.account.service.GuestTokenService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

// 토큰이 없거나 틀려도 여기서 막지 않는다. 401은 SecurityConfig의 경로 규칙이 낸다.
@RequiredArgsConstructor
public class TokenAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final GuestTokenService guestTokenService;
    private final AccessTokenService accessTokenService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null && authorization.startsWith(BEARER)) {
            findAccount(authorization.substring(BEARER.length()))
                    .ifPresent(account -> SecurityContextHolder.getContext()
                            .setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                                    account,
                                    null,
                                    List.of(new SimpleGrantedAuthority(
                                            "ROLE_" + account.role().name())))));
        }
        filterChain.doFilter(request, response);
    }

    private Optional<LoginAccount> findAccount(String token) {
        if (token.startsWith(GuestTokenService.TOKEN_PREFIX)) {
            return guestTokenService.findAccountByValidToken(token);
        }
        return accessTokenService.findAccountByValidToken(token);
    }
}
