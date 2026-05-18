package org.iecr.voting.controller;

import org.iecr.voting.dto.QuorumStatus;
import org.iecr.voting.dto.OptionCount;
import org.iecr.voting.dto.VotingResult;
import org.iecr.voting.entity.Gathering;
import org.iecr.voting.entity.GatheringVoter;
import org.iecr.voting.enums.GatheringStatus;
import org.iecr.voting.enums.TieBehavior;
import org.iecr.voting.enums.VotingItemStatus;
import org.iecr.voting.enums.VotingItemType;
import org.iecr.voting.exception.GatheringNotFoundException;
import org.iecr.voting.exception.QuorumNotMetException;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(GatheringController.class)
@Import(SecurityConfig.class)
@WithMockUser(roles = "ADMIN")
class GatheringControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private GatheringService gatheringService;

    @MockBean
    private VotingService votingService;

    @MockBean
    private VoterService voterService;

    private Gathering buildGathering(Long id, String name) {
        Gathering g = new Gathering();
        g.setName(name);
        g.setDate(LocalDate.of(2025, 6, 1));
        g.setLocation("Main Hall");
        g.setStatus(GatheringStatus.SETUP);
        g.setAttendanceQuorumPct(60);
        // Use reflection to set id since there's no setter
        try {
            var f = Gathering.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(g, id);
            var c = Gathering.class.getDeclaredField("createdAt");
            c.setAccessible(true);
            c.set(g, LocalDateTime.now());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return g;
    }

    private GatheringVoter buildVoter(Long id, Gathering gathering, String name) {
        GatheringVoter v = new GatheringVoter();
        v.setGathering(gathering);
        v.setFullName(name);
        v.setPhoneNumber("555-0001");
        v.setToken("tok-" + id);
        v.setBackupCode("CODE" + id);
        try {
            var f = GatheringVoter.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(v, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return v;
    }

    @Test
    void createGathering_returns201WithLocation() throws Exception {
        Gathering g = buildGathering(1L, "Annual Convention");
        given(gatheringService.createGathering(any(), any(), any(), anyInt())).willReturn(g);

        mockMvc.perform(post("/api/gatherings")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Annual Convention\",\"date\":\"2025-06-01\",\"attendanceQuorumPct\":60}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/gatherings/1")))
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void listGatherings_returns200() throws Exception {
        Gathering g1 = buildGathering(1L, "Convention A");
        Gathering g2 = buildGathering(2L, "Convention B");
        given(gatheringService.listGatherings()).willReturn(List.of(g1, g2));

        mockMvc.perform(get("/api/gatherings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void getGathering_returns200() throws Exception {
        Gathering g = buildGathering(1L, "Annual Convention");
        given(gatheringService.getGathering(1L)).willReturn(g);

        mockMvc.perform(get("/api/gatherings/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Annual Convention"));
    }

    @Test
    void getGathering_returns404WhenNotFound() throws Exception {
        given(gatheringService.getGathering(99L)).willThrow(new GatheringNotFoundException(99L));

        mockMvc.perform(get("/api/gatherings/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void advanceToCheckIn_returns204() throws Exception {
        willDoNothing().given(gatheringService).advanceToCheckIn(1L);

        mockMvc.perform(post("/api/gatherings/1/advance-to-check-in")
                        .with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    void openSession_returns204() throws Exception {
        willDoNothing().given(gatheringService).openSession(1L);

        mockMvc.perform(post("/api/gatherings/1/open-session")
                        .with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    void openSession_returns400WhenQuorumNotMet() throws Exception {
        willThrow(new QuorumNotMetException(3, 10)).given(gatheringService).openSession(1L);

        mockMvc.perform(post("/api/gatherings/1/open-session")
                        .with(csrf()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getQuorumStatus_returns200() throws Exception {
        given(gatheringService.getQuorumStatus(1L)).willReturn(new QuorumStatus(100, 65, 60, true));

        mockMvc.perform(get("/api/gatherings/1/quorum"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quorumReached").value(true));
    }

    @Test
    void addVoter_returns201() throws Exception {
        Gathering g = buildGathering(1L, "Convention");
        GatheringVoter v = buildVoter(10L, g, "Jane Doe");
        given(gatheringService.addVoter(anyLong(), any(), any())).willReturn(v);

        mockMvc.perform(post("/api/gatherings/1/voters")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Jane Doe\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fullName").value("Jane Doe"));
    }

    @Test
    void addVoter_returns400WhenNameBlank() throws Exception {
        mockMvc.perform(post("/api/gatherings/1/voters")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"\",\"phoneNumber\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void importVoters_returns200WithList() throws Exception {
        Gathering g = buildGathering(1L, "Convention");
        GatheringVoter v1 = buildVoter(1L, g, "Alice");
        GatheringVoter v2 = buildVoter(2L, g, "Bob");
        given(gatheringService.importVoters(anyLong(), any())).willReturn(List.of(v1, v2));

        mockMvc.perform(post("/api/gatherings/1/voters/import")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"voters\":[{\"fullName\":\"Alice\"},{\"fullName\":\"Bob\"}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void getProjectorState_returns200() throws Exception {
        Gathering g = buildGathering(1L, "Convention");
        given(gatheringService.getGathering(1L)).willReturn(g);
        given(gatheringService.getQuorumStatus(1L)).willReturn(new QuorumStatus(100, 65, 60, true));
        given(votingService.getCurrentOpenItem(1L)).willReturn(Optional.empty());

        mockMvc.perform(get("/api/gatherings/1/projector"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentOpenItem").doesNotExist());
    }

    private VotingResult buildVotingResult(Long itemId, String title) {
        return new VotingResult(itemId, VotingItemType.RESOLUTION, title, null,
                VotingItemStatus.CLOSED, List.of(), 3, 4, true, null, false, null,
                TieBehavior.STRICT_MAJORITY);
    }

    @Test
    void getProjectorState_includesLastClosedResult_whenNoPinSet() throws Exception {
        Gathering g = buildGathering(1L, "Convention");
        VotingResult lastClosed = buildVotingResult(42L, "Last Resolution");

        given(gatheringService.getGathering(1L)).willReturn(g);
        given(gatheringService.getQuorumStatus(1L)).willReturn(new QuorumStatus(100, 65, 60, true));
        given(votingService.getCurrentOpenItem(1L)).willReturn(Optional.empty());
        given(votingService.getPinnedResult(1L)).willReturn(Optional.empty());
        given(votingService.getLastClosedResult(1L)).willReturn(Optional.of(lastClosed));
        given(votingService.getAllClosedResults(1L)).willReturn(List.of(lastClosed));

        mockMvc.perform(get("/api/gatherings/1/projector"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastClosedResult.itemId").value(42))
                .andExpect(jsonPath("$.closedResults", hasSize(1)));
    }

    @Test
    void getProjectorState_prefersPinnedResultOverLastClosed() throws Exception {
        Gathering g = buildGathering(1L, "Convention");
        VotingResult pinnedResult = buildVotingResult(99L, "Pinned Resolution");
        VotingResult lastClosed = buildVotingResult(50L, "Last Resolution");

        given(gatheringService.getGathering(1L)).willReturn(g);
        given(gatheringService.getQuorumStatus(1L)).willReturn(new QuorumStatus(100, 65, 60, true));
        given(votingService.getCurrentOpenItem(1L)).willReturn(Optional.empty());
        given(votingService.getPinnedResult(1L)).willReturn(Optional.of(pinnedResult));
        given(votingService.getLastClosedResult(1L)).willReturn(Optional.of(lastClosed));
        given(votingService.getAllClosedResults(1L)).willReturn(List.of(lastClosed));

        mockMvc.perform(get("/api/gatherings/1/projector"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastClosedResult.itemId").value(99));
    }

    @Test
    void pinProjectorResult_returns204() throws Exception {
        willDoNothing().given(votingService).pinProjectorResult(1L, 5L);

        mockMvc.perform(post("/api/gatherings/1/projector/pin/5")
                        .with(csrf()))
                .andExpect(status().isNoContent());
    }
}
