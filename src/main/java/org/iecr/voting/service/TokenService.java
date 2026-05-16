package org.iecr.voting.service;

import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.UUID;

@Service
public class TokenService {

    private static final String BACKUP_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int BACKUP_CODE_LENGTH = 6;

    private final SecureRandom secureRandom = new SecureRandom();

    /** Returns a 64-character lowercase hex token (two UUIDs concatenated, dashes removed). */
    public String generateToken() {
        String a = UUID.randomUUID().toString().replace("-", "");
        String b = UUID.randomUUID().toString().replace("-", "");
        return a + b;
    }

    /** Returns a 6-character uppercase alphanumeric code using an unambiguous character set. */
    public String generateBackupCode() {
        StringBuilder sb = new StringBuilder(BACKUP_CODE_LENGTH);
        for (int i = 0; i < BACKUP_CODE_LENGTH; i++) {
            sb.append(BACKUP_CHARS.charAt(secureRandom.nextInt(BACKUP_CHARS.length())));
        }
        return sb.toString();
    }
}
