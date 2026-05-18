package org.iecr.voting.controller;

import org.iecr.voting.exception.AlreadyVotedException;
import org.iecr.voting.exception.GatheringNotFoundException;
import org.iecr.voting.exception.InvalidGatheringStateException;
import org.iecr.voting.service.GatheringService;
import org.iecr.voting.service.VoterService;
import org.iecr.voting.service.VotingService;
import org.iecr.voting.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.BDDMockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({GatheringController.class, VoteController.class})
@Import(SecurityConfig.class)
@WithMockUser(roles = "ADMIN")
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private GatheringService gatheringService;

    @MockBean
    private VotingService votingService;

    @MockBean
    private VoterService voterService;

    @Test
    void notFound_returns404() throws Exception {
        given(gatheringService.getGathering(99L)).willThrow(new GatheringNotFoundException(99L));

        mockMvc.perform(get("/api/gatherings/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void conflict_returns409() throws Exception {
        willThrow(new AlreadyVotedException(1L, 1L))
                .given(votingService).submitVote("tok", 1L);

        mockMvc.perform(post("/api/vote/submit")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"tok\",\"optionId\":1}"))
                .andExpect(status().isConflict());
    }

    @Test
    void badRequest_returns400_forInvalidGatheringState() throws Exception {
        willThrow(new InvalidGatheringStateException("not ready"))
                .given(gatheringService).openSession(1L);

        mockMvc.perform(post("/api/gatherings/1/open-session")
                        .with(csrf()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void badRequest_returns400_forValidationFailure() throws Exception {
        mockMvc.perform(post("/api/gatherings")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
