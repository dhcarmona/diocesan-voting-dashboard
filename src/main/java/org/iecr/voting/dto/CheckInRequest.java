package org.iecr.voting.dto;

import jakarta.validation.constraints.NotBlank;

public record CheckInRequest(
        @NotBlank String token
) {}
