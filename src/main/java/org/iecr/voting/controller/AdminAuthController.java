package org.iecr.voting.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.iecr.voting.config.AdminSessionAuthFilter;
import org.iecr.voting.dto.LoginRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/auth")
public class AdminAuthController {

    @Value("${admin.password}")
    private String adminPassword;

    @PostMapping("/login")
    public ResponseEntity<Map<String, String>> login(@RequestBody LoginRequest request) {
        if (adminPassword.equals(request.password())) {
            String token = UUID.randomUUID().toString();
            AdminSessionAuthFilter.addToken(token);
            return ResponseEntity.ok(Map.of("token", token));
        }
        return ResponseEntity.status(401).body(Map.of("message", "Invalid password"));
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(HttpServletRequest httpRequest) {
        String token = httpRequest.getHeader("X-Admin-Token");
        if (token != null) {
            AdminSessionAuthFilter.removeToken(token);
        }
        return ResponseEntity.ok(Map.of("message", "Logged out"));
    }
}
