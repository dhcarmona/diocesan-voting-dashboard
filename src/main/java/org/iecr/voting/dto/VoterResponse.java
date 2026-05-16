package org.iecr.voting.dto;

import org.iecr.voting.entity.GatheringVoter;

import java.time.LocalDateTime;

public record VoterResponse(
        Long id,
        String fullName,
        String phoneNumber,
        String token,
        String backupCode,
        LocalDateTime checkedInAt,
        LocalDateTime departedAt,
        boolean present
) {
    public static VoterResponse from(GatheringVoter v) {
        return new VoterResponse(
                v.getId(),
                v.getFullName(),
                v.getPhoneNumber(),
                v.getToken(),
                v.getBackupCode(),
                v.getCheckedInAt(),
                v.getDepartedAt(),
                v.isPresent()
        );
    }
}
