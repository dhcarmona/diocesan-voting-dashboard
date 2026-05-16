package org.iecr.voting.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ImportVotersRequest(
        @NotNull @Size(min = 1) List<@Valid AddVoterRequest> voters
) {}
