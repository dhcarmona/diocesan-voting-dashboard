package org.iecr.voting.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AdminSessionAuthFilterTest {

    private final AdminSessionAuthFilter filter = new AdminSessionAuthFilter();

    @AfterEach
    void clearAll() {
        SecurityContextHolder.clearContext();
        AdminSessionAuthFilter.removeToken("valid-token");
    }

    @Test
    void doFilter_setsAuthentication_whenTokenIsValid() throws Exception {
        AdminSessionAuthFilter.addToken("valid-token");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("admin_session", "valid-token"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getName()).isEqualTo("admin");
        verify(chain).doFilter(request, response);
    }

    @Test
    void doFilter_doesNotSetAuthentication_whenNoTokenHeader() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(chain).doFilter(request, response);
    }

    @Test
    void doFilter_doesNotSetAuthentication_whenTokenIsInvalid() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Admin-Token", "bogus-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(chain).doFilter(request, response);
    }

    @Test
    void doFilter_doesNotReplaceExistingAuthentication() throws Exception {
        AdminSessionAuthFilter.addToken("valid-token");
        // Pre-set an authentication
        org.springframework.security.authentication.UsernamePasswordAuthenticationToken existing =
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        "other-user", null, java.util.List.of());
        SecurityContextHolder.getContext().setAuthentication(existing);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Admin-Token", "valid-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, chain);

        // Still the original auth
        assertThat(SecurityContextHolder.getContext().getAuthentication().getName()).isEqualTo("other-user");
        verify(chain).doFilter(request, response);
    }

    @Test
    void removeToken_preventsSubsequentAuthentication() throws Exception {
        AdminSessionAuthFilter.addToken("temp-token");
        AdminSessionAuthFilter.removeToken("temp-token");

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Admin-Token", "temp-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
