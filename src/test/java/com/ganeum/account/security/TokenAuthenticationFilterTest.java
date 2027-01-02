package com.ganeum.account.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ganeum.account.service.AccessTokenService;
import com.ganeum.account.service.GuestTokenService;
import com.ganeum.global.error.SecurityErrorHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.CannotCreateTransactionException;

@DisplayName("토큰 확인 필터")
class TokenAuthenticationFilterTest {

    @Test
    @DisplayName("DB가 멈춰 비회원 토큰을 확인하지 못하면, 로그인하라고 하지 않고 오류 처리기로 넘긴다")
    void databaseFailureIsNotUnauthenticated() throws Exception {
        // given
        GuestTokenService guestTokenService = mock(GuestTokenService.class);
        SecurityErrorHandler securityErrorHandler = mock(SecurityErrorHandler.class);
        CannotCreateTransactionException failure = new CannotCreateTransactionException("DB is down");
        when(guestTokenService.findAccountByValidToken(anyString())).thenThrow(failure);
        TokenAuthenticationFilter filter = new TokenAuthenticationFilter(
                guestTokenService, mock(AccessTokenService.class), mock(AdminAccounts.class), securityErrorHandler);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer gst_token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain filterChain = new MockFilterChain();

        // when
        filter.doFilter(request, response, filterChain);

        // then
        verify(securityErrorHandler).handleFailure(request, response, failure);
        assertThat(filterChain.getRequest()).isNull();
    }
}
