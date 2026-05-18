package org.iecr.voting.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public class AdminSessionAuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(AdminSessionAuthFilter.class);

    private static final Duration TOKEN_TTL = Duration.ofHours(8);

    /** token → expiry timestamp */
    private static final ConcurrentHashMap<String, Instant> VALID_TOKENS = new ConcurrentHashMap<>();

    public static void addToken(String token) {
        VALID_TOKENS.put(token, Instant.now().plus(TOKEN_TTL));
        log.debug("Admin token issued. Active sessions: {}", VALID_TOKENS.size());
    }

    public static void removeToken(String token) {
        VALID_TOKENS.remove(token);
    }

    private static boolean isTokenValid(String token) {
        Instant expiry = VALID_TOKENS.get(token);
        if (expiry == null) return false;
        if (Instant.now().isAfter(expiry)) {
            VALID_TOKENS.remove(token);
            log.debug("Expired admin token evicted.");
            return false;
        }
        return true;
    }

    private static String extractTokenFromCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        for (Cookie cookie : cookies) {
            if ("admin_session".equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = extractTokenFromCookie(request);
        log.trace("[AdminAuthFilter] {} {} | cookie present={} valid={}",
                request.getMethod(), request.getRequestURI(),
                token != null,
                token != null && isTokenValid(token));

        if (token != null && isTokenValid(token)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                    "admin", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
            SecurityContextHolder.getContext().setAuthentication(auth);
        }
        chain.doFilter(request, response);
    }
}

