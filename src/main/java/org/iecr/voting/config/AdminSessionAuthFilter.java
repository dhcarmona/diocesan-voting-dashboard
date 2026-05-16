package org.iecr.voting.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class AdminSessionAuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(AdminSessionAuthFilter.class);

    // Simple in-memory token store — single-admin use case
    private static final Set<String> VALID_TOKENS = ConcurrentHashMap.newKeySet();

    public static void addToken(String token) {
        VALID_TOKENS.add(token);
        log.debug("Token added. Store size: {}", VALID_TOKENS.size());
    }

    public static void removeToken(String token) {
        VALID_TOKENS.remove(token);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = request.getHeader("X-Admin-Token");
        log.debug("[AdminAuthFilter] {} {} | token present={} valid={}",
                request.getMethod(), request.getRequestURI(),
                token != null,
                token != null && VALID_TOKENS.contains(token));

        if (token != null && VALID_TOKENS.contains(token)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                    "admin", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
            SecurityContextHolder.getContext().setAuthentication(auth);
            log.debug("[AdminAuthFilter] Authentication set successfully");
        }
        chain.doFilter(request, response);
    }
}

