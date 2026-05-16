package org.iecr.voting.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record SubmitVoteRequest(
        @NotBlank String token,
        @NotNull Long optionId
) {}
