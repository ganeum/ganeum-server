package com.ganeum.account.security;

import com.ganeum.account.LoginAccount;
import com.ganeum.account.service.AccessTokenService;
import com.ganeum.account.service.GuestTokenService;
import com.ganeum.global.error.SecurityErrorHandler;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.TransactionException;
import org.springframework.web.filter.OncePerRequestFilter;

// 여기서 401을 내면 만료된 토큰이 붙은 로그인 요청까지 막힌다.
@RequiredArgsConstructor
public class TokenAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final GuestTokenService guestTokenService;
    private final AccessTokenService accessTokenService;
    private final AdminAccounts adminAccounts;
    private final SecurityErrorHandler securityErrorHandler;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String authorizationHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorizationHeader != null && authorizationHeader.startsWith(BEARER_PREFIX)) {
            try {
                findAccount(authorizationHeader.substring(BEARER_PREFIX.length()))
                        .ifPresent(account -> SecurityContextHolder.getContext()
                                .setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                                        account, null, authoritiesOf(account))));
            } catch (DataAccessException | TransactionException exception) {
                securityErrorHandler.handleFailure(request, response, exception);
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    // 관리자가 회원 전용 API도 부를 수 있게 회원 권한에 더한다.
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
