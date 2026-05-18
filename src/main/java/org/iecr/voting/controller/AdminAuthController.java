package org.iecr.voting.controller;

import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.iecr.voting.config.AdminSessionAuthFilter;
import org.iecr.voting.dto.LoginRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/admin/auth")
public class AdminAuthController {

    private static final Logger log = LoggerFactory.getLogger(AdminAuthController.class);

    private static final int MAX_LOGIN_ATTEMPTS = 5;
    private static final Duration LOCKOUT_DURATION = Duration.ofMinutes(5);
    private static final String SESSION_COOKIE = "admin_session";

    private final PasswordEncoder passwordEncoder;

    @Value("${admin.password:}")
    private String rawPassword;

    /** BCrypt hash computed once at startup from the configured plaintext password. */
    private String encodedPassword;

    /** Per-IP login attempt tracking for brute-force protection. */
    private final ConcurrentHashMap<String, LoginAttemptTracker> loginAttempts = new ConcurrentHashMap<>();

    public AdminAuthController(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    @PostConstruct
    void validateAndEncodePassword() {
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new IllegalStateException(
                "Admin password is not configured. Set the ADMIN_PASSWORD environment variable.");
        }
        if (rawPassword.length() < 12) {
            throw new IllegalStateException(
                "Admin password is too short (minimum 12 characters). Set a stronger ADMIN_PASSWORD.");
        }
        this.encodedPassword = passwordEncoder.encode(rawPassword);
        this.rawPassword = null; // drop plaintext from heap
        log.info("Admin password validated and encoded successfully.");
    }

    @PostMapping("/login")
    public ResponseEntity<Void> login(
            @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        String remoteIp = httpRequest.getRemoteAddr();
        LoginAttemptTracker tracker = loginAttempts.computeIfAbsent(remoteIp, k -> new LoginAttemptTracker());

        if (tracker.isLockedOut()) {
            log.warn("Login blocked for IP {} — too many failed attempts.", remoteIp);
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
        }

        if (request.password() != null && passwordEncoder.matches(request.password(), encodedPassword)) {
            tracker.reset();
            String token = UUID.randomUUID().toString();
            AdminSessionAuthFilter.addToken(token);

            ResponseCookie cookie = ResponseCookie.from(SESSION_COOKIE, token)
                    .httpOnly(true)
                    .sameSite("Strict")
                    .path("/")
                    .maxAge(Duration.ofHours(8))
                    .build();
            httpResponse.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
            return ResponseEntity.ok().build();
        }

        tracker.recordFailure();
        log.warn("Failed login attempt from IP {}. Attempts: {}", remoteIp, tracker.attemptCount());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    /** Authenticated heartbeat — returns 200 if the session cookie is valid, 401 otherwise. */
    @GetMapping("/check")
    public ResponseEntity<Void> checkAuth() {
        return ResponseEntity.ok().build();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        Cookie[] cookies = httpRequest.getCookies();
        if (cookies != null) {
            for (Cookie c : cookies) {
                if (SESSION_COOKIE.equals(c.getName())) {
                    AdminSessionAuthFilter.removeToken(c.getValue());
                    break;
                }
            }
        }
        ResponseCookie clear = ResponseCookie.from(SESSION_COOKIE, "")
                .httpOnly(true)
                .sameSite("Strict")
                .path("/")
                .maxAge(0)
                .build();
        httpResponse.addHeader(HttpHeaders.SET_COOKIE, clear.toString());
        return ResponseEntity.ok().build();
    }

    private static final class LoginAttemptTracker {
        private int attempts = 0;
        private Instant lockoutUntil = Instant.EPOCH;

        synchronized boolean isLockedOut() {
            return Instant.now().isBefore(lockoutUntil);
        }

        synchronized void recordFailure() {
            attempts++;
            if (attempts >= MAX_LOGIN_ATTEMPTS) {
                lockoutUntil = Instant.now().plus(LOCKOUT_DURATION);
                attempts = 0;
            }
        }

        synchronized void reset() {
            attempts = 0;
            lockoutUntil = Instant.EPOCH;
        }

        synchronized int attemptCount() {
            return attempts;
        }
    }
}
