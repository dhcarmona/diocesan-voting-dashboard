package org.iecr.voting.dto;

import org.iecr.voting.entity.GatheringVoter;

public record VoterSummaryResponse(
        Long id,
        String fullName,
        String token,
        boolean present
) {
    public static VoterSummaryResponse from(GatheringVoter v) {
        return new VoterSummaryResponse(
                v.getId(),
                v.getFullName(),
                v.getToken(),
                v.isPresent()
        );
    }
}
