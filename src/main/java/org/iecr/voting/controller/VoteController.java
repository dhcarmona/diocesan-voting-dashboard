package org.iecr.voting.controller;

import org.iecr.voting.dto.*;
import org.iecr.voting.entity.GatheringVoter;
import org.iecr.voting.entity.VotingItem;
import org.iecr.voting.entity.VotingOption;
import org.iecr.voting.service.VoterService;
import org.iecr.voting.service.VotingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/vote")
public class VoteController {

    private final VoterService voterService;
    private final VotingService votingService;

    public VoteController(VoterService voterService, VotingService votingService) {
        this.voterService = voterService;
        this.votingService = votingService;
    }

    @PostMapping("/check-in")
    public VoterSummaryResponse checkIn(@Valid @RequestBody CheckInRequest request) {
        GatheringVoter voter = voterService.checkIn(request.token());
        return VoterSummaryResponse.from(voter);
    }

    @PostMapping("/check-in/code")
    public VoterSummaryResponse checkInByCode(@Valid @RequestBody CheckInByCodeRequest request) {
        GatheringVoter voter = voterService.checkInByBackupCode(request.code());
        return VoterSummaryResponse.from(voter);
    }

    @PostMapping("/submit")
    public ResponseEntity<Void> submitVote(@Valid @RequestBody SubmitVoteRequest request) {
        votingService.submitVote(request.token(), request.optionId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public VoterSummaryResponse getMe(@RequestHeader("X-Voter-Token") String token) {
        GatheringVoter voter = voterService.getVoterByToken(token);
        return VoterSummaryResponse.from(voter);
    }

    @GetMapping("/current-item")
    public ResponseEntity<VotingItemResponse> getCurrentItem(@RequestHeader("X-Voter-Token") String token) {
        GatheringVoter voter = voterService.getVoterByToken(token);
        Long gatheringId = voter.getGathering().getId();
        Optional<VotingItem> openItem = votingService.getCurrentOpenItem(gatheringId);
        if (openItem.isEmpty()) {
            return ResponseEntity.noContent().build();
        }
        VotingItem item = openItem.get();
        List<VotingOption> options = votingService.getOptionsForItem(item.getId());
        return ResponseEntity.ok(VotingItemResponse.from(item, options));
    }
}
