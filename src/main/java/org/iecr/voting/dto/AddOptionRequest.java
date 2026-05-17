package org.iecr.voting.dto;

import jakarta.validation.constraints.NotBlank;

public record AddOptionRequest(
        @NotBlank String label,
        boolean isAffirmative,
        String color
) {}
