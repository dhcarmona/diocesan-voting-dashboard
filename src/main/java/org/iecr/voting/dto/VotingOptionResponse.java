package org.iecr.voting.dto;

import org.iecr.voting.entity.VotingOption;

public record VotingOptionResponse(
        Long id,
        String label,
        Integer sequence,
        boolean isAffirmative,
        String color
) {
    public static VotingOptionResponse from(VotingOption o) {
        return new VotingOptionResponse(
                o.getId(),
                o.getLabel(),
                o.getSequence(),
                o.isAffirmative(),
                o.getColor()
        );
    }
}
