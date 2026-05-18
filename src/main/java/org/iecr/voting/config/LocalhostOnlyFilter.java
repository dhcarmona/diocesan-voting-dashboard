package org.iecr.voting.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;

public class LocalhostOnlyFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(LocalhostOnlyFilter.class);

    private static boolean isLoopback(String remoteAddr) {
        try {
            return InetAddress.getByName(remoteAddr).isLoopbackAddress();
        } catch (UnknownHostException e) {
            return false;
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        boolean isAdminRoute = path.startsWith("/api/admin");
        boolean isGatheringsRoute = path.startsWith("/api/gatherings") && !isProjectorEndpoint(request);

        if (isAdminRoute || isGatheringsRoute) {
            String remoteAddr = request.getRemoteAddr();
            log.trace("[LocalhostFilter] {} {} | remoteAddr={}", request.getMethod(), path, remoteAddr);
            if (!isLoopback(remoteAddr)) {
                log.warn("[LocalhostFilter] BLOCKED {} from {}", path, remoteAddr);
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

