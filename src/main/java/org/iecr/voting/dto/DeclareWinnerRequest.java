package org.iecr.voting.dto;

import jakarta.validation.constraints.NotNull;

public record DeclareWinnerRequest(
        @NotNull Long optionId
) {}
