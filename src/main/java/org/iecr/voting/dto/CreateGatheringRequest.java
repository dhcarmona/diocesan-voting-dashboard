package org.iecr.voting.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record CreateGatheringRequest(
        @NotBlank String name,
        @NotNull LocalDate date,
        String location,
        @NotNull @Min(1) @Max(100) Integer attendanceQuorumPct
) {}
