package org.iecr.voting.controller;

import org.iecr.voting.dto.OptionCount;
import org.iecr.voting.dto.VotingResult;
import org.iecr.voting.entity.Gathering;
import org.iecr.voting.entity.VotingItem;
import org.iecr.voting.entity.VotingOption;
import org.iecr.voting.enums.GatheringStatus;
import org.iecr.voting.enums.TieBehavior;
import org.iecr.voting.enums.VotingItemStatus;
import org.iecr.voting.enums.VotingItemType;
import org.iecr.voting.exception.InvalidGatheringStateException;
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

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(VotingItemController.class)
@Import(SecurityConfig.class)
@WithMockUser(roles = "ADMIN")
class VotingItemControllerTest {

    @Autowired
    private MockMvc mockMvc;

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

    private VotingItem buildItem(Long id, Gathering gathering, VotingItemStatus status) {
        VotingItem item = new VotingItem();
        item.setGathering(gathering);
        item.setType(VotingItemType.RESOLUTION);
        item.setTitle("Test Resolution");
        item.setSequence(1);
        item.setStatus(status);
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

    private VotingOption buildOption(Long id, VotingItem item, String label) {
        VotingOption opt = new VotingOption();
        opt.setVotingItem(item);
        opt.setLabel(label);
        opt.setSequence(1);
        opt.setAffirmative(true);
        try {
            var f = VotingOption.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(opt, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return opt;
    }

    @Test
    void createVotingItem_returns201() throws Exception {
        Gathering g = buildGathering(1L);
        VotingItem item = buildItem(10L, g, VotingItemStatus.PENDING);
        VotingOption opt1 = buildOption(1L, item, "Yes");
        VotingOption opt2 = buildOption(2L, item, "No");

        given(votingService.addVotingItem(eq(1L), any(), any(), any(), any(), any(), any(), anyBoolean()))
                .willReturn(item);
        given(votingService.addOption(eq(10L), eq("Yes"), eq(true), any())).willReturn(opt1);
        given(votingService.addOption(eq(10L), eq("No"), eq(false), any())).willReturn(opt2);

        mockMvc.perform(post("/api/gatherings/1/items")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"RESOLUTION\",\"title\":\"Test Resolution\"," +
                                "\"approvalThresholdPct\":50,\"approvalDenominator\":\"VOTES_CAST\"," +
                                "\"showLiveCounts\":false," +
                                "\"options\":[{\"label\":\"Yes\",\"isAffirmative\":true},{\"label\":\"No\",\"isAffirmative\":false}]}"))
                .andExpect(status().isCreated());
    }

    @Test
    void createVotingItem_returns400WhenTypeNull() throws Exception {
        mockMvc.perform(post("/api/gatherings/1/items")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Test\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listVotingItems_returns200() throws Exception {
        Gathering g = buildGathering(1L);
        VotingItem item1 = buildItem(1L, g, VotingItemStatus.PENDING);
        VotingItem item2 = buildItem(2L, g, VotingItemStatus.OPEN);

        given(votingService.getItemsForGathering(1L)).willReturn(List.of(item1, item2));
        given(votingService.getOptionsForItem(anyLong())).willReturn(List.of());

        mockMvc.perform(get("/api/gatherings/1/items"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void openVotingItem_returns200WithUpdatedItem() throws Exception {
        Gathering g = buildGathering(1L);
        VotingItem item = buildItem(5L, g, VotingItemStatus.OPEN);

        given(votingService.openVotingItem(5L)).willReturn(item);
        given(votingService.getOptionsForItem(5L)).willReturn(List.of());

        mockMvc.perform(post("/api/gatherings/1/items/5/open")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void closeVotingItem_returns200() throws Exception {
        Gathering g = buildGathering(1L);
        VotingItem item = buildItem(5L, g, VotingItemStatus.CLOSED);

        given(votingService.closeVotingItem(5L)).willReturn(item);
        given(votingService.getOptionsForItem(5L)).willReturn(List.of());

        mockMvc.perform(post("/api/gatherings/1/items/5/close")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));
    }

    @Test
    void getResults_returns200() throws Exception {
        VotingResult result = new VotingResult(
                5L, VotingItemType.RESOLUTION, "Test Resolution", null, VotingItemStatus.CLOSED,
                List.of(new OptionCount(1L, "Yes", 10, 100.0, true, null)),
                10, 15, true, null, false, null, TieBehavior.STRICT_MAJORITY
        );
        given(votingService.getResults(5L)).willReturn(result);

        mockMvc.perform(get("/api/gatherings/1/items/5/results"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itemId").value(5));
    }

    @Test
    void declareTieWinner_returns204() throws Exception {
        willDoNothing().given(votingService).declareTieWinner(5L, 2L);

        mockMvc.perform(post("/api/gatherings/1/items/5/declare-winner")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"optionId\":2}"))
                .andExpect(status().isNoContent());
    }

    @Test
    void openVotingItem_returns400WhenAnotherIsOpen() throws Exception {
        given(votingService.openVotingItem(5L))
                .willThrow(new InvalidGatheringStateException("Another voting item is already open"));

        mockMvc.perform(post("/api/gatherings/1/items/5/open")
                        .with(csrf()))
                .andExpect(status().isBadRequest());
    }
}
