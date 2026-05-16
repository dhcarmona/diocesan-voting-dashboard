package org.iecr.voting.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class TokenServiceTest {

    @InjectMocks
    private TokenService tokenService;

    @Test
    void generateToken_producesCorrectLength() {
        assertThat(tokenService.generateToken()).hasSize(64);
    }

    @Test
    void generateToken_producesOnlyHexChars() {
        String token = tokenService.generateToken();
        assertThat(token).matches("[0-9a-f]{64}");
    }

    @Test
    void generateToken_producesUniqueValues() {
        Set<String> tokens = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            tokens.add(tokenService.generateToken());
        }
        assertThat(tokens).hasSize(1000);
    }

    @Test
    void generateBackupCode_producesCorrectLength() {
        assertThat(tokenService.generateBackupCode()).hasSize(6);
    }

    @Test
    void generateBackupCode_producesOnlyValidChars() {
        String code = tokenService.generateBackupCode();
        assertThat(code).matches("[A-HJ-NP-Z2-9]{6}");
    }

    @Test
    void generateBackupCode_producesUniqueValues() {
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            codes.add(tokenService.generateBackupCode());
        }
        // Allow up to 2 collisions
        assertThat(codes.size()).isGreaterThanOrEqualTo(998);
    }
}
