package org.iecr.voting.controller;

import org.iecr.voting.entity.Gathering;
import org.iecr.voting.entity.GatheringVoter;
import org.iecr.voting.entity.VotingItem;
import org.iecr.voting.enums.GatheringStatus;
import org.iecr.voting.enums.VotingItemStatus;
import org.iecr.voting.enums.VotingItemType;
import org.iecr.voting.exception.AlreadyVotedException;
import org.iecr.voting.exception.VoterAlreadyCheckedInException;
import org.iecr.voting.exception.VoterNotFoundException;
import org.iecr.voting.exception.VotingNotOpenException;
import org.iecr.voting.service.VoterService;
import org.iecr.voting.service.VotingService;
import org.iecr.voting.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(VoteController.class)
@Import(SecurityConfig.class)
class VoteControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private VoterService voterService;

    @MockBean
    private VotingService votingService;

    private Gathering buildGathering(Long id) {
        Gathering g = new Gathering();
        g.setName("Convention");
        g.setDate(LocalDate.of(2025, 6, 1));
        g.setStatus(GatheringStatus.IN_SESSION);
        g.setAttendanceQuorumPct(60);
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

    private GatheringVoter buildVoter(Long id, Gathering gathering, String name, boolean checkedIn) {
        GatheringVoter v = new GatheringVoter();
        v.setGathering(gathering);
        v.setFullName(name);
        v.setPhoneNumber("555-0000");
        v.setToken("abc");
        v.setBackupCode("CODE1");
        if (checkedIn) {
            v.setCheckedInAt(LocalDateTime.now());
        }
        try {
            var f = GatheringVoter.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(v, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return v;
    }

    private VotingItem buildItem(Long id, Gathering gathering) {
        VotingItem item = new VotingItem();
        item.setGathering(gathering);
        item.setType(VotingItemType.RESOLUTION);
        item.setTitle("Active Vote");
        item.setSequence(1);
        item.setStatus(VotingItemStatus.OPEN);
        item.setApprovalThresholdPct(50);
        try {
            var f = VotingItem.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(item, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return item;
    }

    @Test
    void checkIn_returns200WithVoterSummary() throws Exception {
        Gathering g = buildGathering(1L);
        GatheringVoter voter = buildVoter(1L, g, "Alice Smith", true);
        given(voterService.checkIn("abc")).willReturn(voter);

        mockMvc.perform(post("/api/vote/check-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"abc\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Alice Smith"));
    }

    @Test
    void checkIn_returns404WhenTokenNotFound() throws Exception {
        given(voterService.checkIn("bad")).willThrow(new VoterNotFoundException("bad"));

        mockMvc.perform(post("/api/vote/check-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"bad\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void checkIn_returns409WhenAlreadyCheckedIn() throws Exception {
        given(voterService.checkIn("abc")).willThrow(new VoterAlreadyCheckedInException(1L));

        mockMvc.perform(post("/api/vote/check-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"abc\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void checkInByCode_returns200() throws Exception {
        Gathering g = buildGathering(1L);
        GatheringVoter voter = buildVoter(2L, g, "Bob Jones", true);
        given(voterService.checkInByBackupCode("CODE1")).willReturn(voter);

        mockMvc.perform(post("/api/vote/check-in/code")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"CODE1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Bob Jones"));
    }

    @Test
    void submitVote_returns204() throws Exception {
        willDoNothing().given(votingService).submitVote("abc", 1L);

        mockMvc.perform(post("/api/vote/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"abc\",\"optionId\":1}"))
                .andExpect(status().isNoContent());
    }

    @Test
    void submitVote_returns409WhenAlreadyVoted() throws Exception {
        willThrow(new AlreadyVotedException(1L, 1L)).given(votingService).submitVote("abc", 1L);

        mockMvc.perform(post("/api/vote/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"abc\",\"optionId\":1}"))
                .andExpect(status().isConflict());
    }

    @Test
    void submitVote_returns400WhenItemClosed() throws Exception {
        willThrow(new VotingNotOpenException(1L)).given(votingService).submitVote("abc", 1L);

        mockMvc.perform(post("/api/vote/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"abc\",\"optionId\":1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getMe_returns200() throws Exception {
        Gathering g = buildGathering(1L);
        GatheringVoter voter = buildVoter(1L, g, "Alice Smith", true);
        given(voterService.getVoterByToken("abc")).willReturn(voter);

        mockMvc.perform(get("/api/vote/me").header("X-Voter-Token", "abc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Alice Smith"));
    }

    @Test
    void getCurrentItem_returns200WhenItemOpen() throws Exception {
        Gathering g = buildGathering(1L);
        GatheringVoter voter = buildVoter(1L, g, "Alice", true);
        VotingItem item = buildItem(5L, g);

        given(voterService.getVoterByToken("abc")).willReturn(voter);
        given(votingService.getCurrentOpenItem(1L)).willReturn(Optional.of(item));
        given(votingService.getOptionsForItem(5L)).willReturn(List.of());

        mockMvc.perform(get("/api/vote/current-item").header("X-Voter-Token", "abc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5));
    }

    @Test
    void getCurrentItem_returns204WhenNoOpenItem() throws Exception {
        Gathering g = buildGathering(1L);
        GatheringVoter voter = buildVoter(1L, g, "Alice", true);

        given(voterService.getVoterByToken("abc")).willReturn(voter);
        given(votingService.getCurrentOpenItem(1L)).willReturn(Optional.empty());

        mockMvc.perform(get("/api/vote/current-item").header("X-Voter-Token", "abc"))
                .andExpect(status().isNoContent());
    }
}
