package org.iecr.voting.dto;

import jakarta.validation.constraints.NotBlank;

public record AddVoterRequest(
        @NotBlank String fullName,
        String phoneNumber
) {}
