package org.iecr.voting.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.iecr.voting.enums.ApprovalDenominator;
import org.iecr.voting.enums.TieBehavior;
import org.iecr.voting.enums.VotingItemType;

import java.util.List;

public record CreateVotingItemRequest(
        @NotNull VotingItemType type,
        @NotBlank String title,
        String bodyText,
        Integer approvalThresholdPct,
        ApprovalDenominator approvalDenominator,
        TieBehavior tieBehavior,
        boolean showLiveCounts,
        @NotNull @Size(min = 2) List<@Valid AddOptionRequest> options
) {}
