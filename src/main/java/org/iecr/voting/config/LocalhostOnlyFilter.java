package org.iecr.voting.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

public class LocalhostOnlyFilter extends OncePerRequestFilter {

    private static final String LOCALHOST_V4 = "127.0.0.1";
    private static final String LOCALHOST_V6 = "::1";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if (path.startsWith("/api/gatherings") && !isProjectorEndpoint(request)) {
            String remoteAddr = request.getRemoteAddr();
            if (!LOCALHOST_V4.equals(remoteAddr) && !LOCALHOST_V6.equals(remoteAddr)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Access restricted to localhost");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private boolean isProjectorEndpoint(HttpServletRequest request) {
        return "GET".equalsIgnoreCase(request.getMethod())
                && request.getRequestURI().matches("/api/gatherings/[^/]+/projector");
    }
}
