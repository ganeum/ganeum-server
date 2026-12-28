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
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

// 토큰이 유효하면 요청한 계정을 기록하고, 없거나 틀리면 기록하지 않은 채 다음 필터로 넘긴다.
// 여기서 바로 401을 내면 만료된 토큰이 붙은 로그인 요청(/api/v1/auth/**)까지 막혀 새 토큰을 받을 수 없다.
// 계정이 필요한 경로인지는 뒤에서 SecurityConfig의 경로 규칙이 보고, 기록된 계정이 없으면 401을 낸다.
@RequiredArgsConstructor
public class TokenAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final GuestTokenService guestTokenService;
    private final AccessTokenService accessTokenService;
    private final AdminAccounts adminAccounts;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String authorizationHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorizationHeader != null && authorizationHeader.startsWith(BEARER_PREFIX)) {
            findAccount(authorizationHeader.substring(BEARER_PREFIX.length()))
                    .ifPresent(account -> SecurityContextHolder.getContext()
                            .setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                                    account, null, authoritiesOf(account))));
        }
        filterChain.doFilter(request, response);
    }

    // 관리자도 회원이므로 회원 권한에 관리자 권한을 더한다. 바꿔치기하면 관리자가 회원 전용 API를 부르지 못한다.
    private List<GrantedAuthority> authoritiesOf(LoginAccount account) {
        GrantedAuthority accountAuthority =
                new SimpleGrantedAuthority("ROLE_" + account.role().name());
        if (adminAccounts.contains(account)) {
            return List.of(accountAuthority, new SimpleGrantedAuthority("ROLE_ADMIN"));
        }
        return List.of(accountAuthority);
    }

    private Optional<LoginAccount> findAccount(String token) {
        if (token.startsWith(GuestTokenService.GUEST_TOKEN_PREFIX)) {
            return guestTokenService.findAccountByValidToken(token);
        }
        return accessTokenService.findAccountByValidToken(token);
    }
}
