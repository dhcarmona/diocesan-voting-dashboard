package org.iecr.voting.controller;

import org.iecr.voting.dto.*;
import org.iecr.voting.entity.VotingItem;
import org.iecr.voting.entity.VotingOption;
import org.iecr.voting.service.GatheringService;
import org.iecr.voting.service.VoterService;
import org.iecr.voting.service.VotingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/gatherings")
public class GatheringController {

    private final GatheringService gatheringService;
    private final VotingService votingService;
    private final VoterService voterService;

    public GatheringController(GatheringService gatheringService,
                               VotingService votingService,
                               VoterService voterService) {
        this.gatheringService = gatheringService;
        this.votingService = votingService;
        this.voterService = voterService;
    }

    @PostMapping
    public ResponseEntity<GatheringResponse> createGathering(@Valid @RequestBody CreateGatheringRequest request) {
        var gathering = gatheringService.createGathering(
                request.name(), request.date(), request.location(), request.attendanceQuorumPct());
        URI location = URI.create("/api/gatherings/" + gathering.getId());
        return ResponseEntity.created(location).body(GatheringResponse.from(gathering));
    }

    @GetMapping
    public List<GatheringResponse> listGatherings() {
        return gatheringService.listGatherings().stream()
                .map(GatheringResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public GatheringResponse getGathering(@PathVariable Long id) {
        return GatheringResponse.from(gatheringService.getGathering(id));
    }

    @PostMapping("/{id}/advance-to-check-in")
    public ResponseEntity<Void> advanceToCheckIn(@PathVariable Long id) {
        gatheringService.advanceToCheckIn(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/open-session")
    public ResponseEntity<Void> openSession(@PathVariable Long id) {
        gatheringService.openSession(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/close")
    public ResponseEntity<Void> closeGathering(@PathVariable Long id) {
        gatheringService.closeGathering(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/quorum")
    public QuorumStatus getQuorumStatus(@PathVariable Long id) {
        return gatheringService.getQuorumStatus(id);
    }

    @GetMapping("/{id}/voters")
    public List<VoterResponse> getVoters(@PathVariable Long id) {
        return gatheringService.getVoters(id).stream()
                .map(VoterResponse::from)
                .toList();
    }

    @PostMapping("/{id}/voters")
    public ResponseEntity<VoterResponse> addVoter(@PathVariable Long id,
                                                   @Valid @RequestBody AddVoterRequest request) {
        var voter = gatheringService.addVoter(id, request.fullName(), request.phoneNumber());
        URI location = URI.create("/api/gatherings/" + id + "/voters/" + voter.getId());
        return ResponseEntity.created(location).body(VoterResponse.from(voter));
    }

    @DeleteMapping("/{id}/voters/{voterId}")
    public ResponseEntity<Void> removeVoter(@PathVariable Long id, @PathVariable Long voterId) {
        gatheringService.removeVoter(id, voterId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/voters/import")
    public List<VoterResponse> importVoters(@PathVariable Long id,
                                             @Valid @RequestBody ImportVotersRequest request) {
        List<VoterImportDto> dtos = request.voters().stream()
                .map(r -> new VoterImportDto(r.fullName(), r.phoneNumber()))
                .toList();
        return gatheringService.importVoters(id, dtos).stream()
                .map(VoterResponse::from)
                .toList();
    }

    @PostMapping("/{id}/voters/{voterId}/depart")
    public VoterResponse markDeparted(@PathVariable Long id, @PathVariable Long voterId) {
        return VoterResponse.from(voterService.markDeparted(voterId));
    }

    @PostMapping("/{id}/voters/{voterId}/return")
    public VoterResponse markReturned(@PathVariable Long id, @PathVariable Long voterId) {
        return VoterResponse.from(voterService.markReturned(voterId));
    }

    @GetMapping("/{id}/projector")
    public ProjectorStateResponse getProjectorState(@PathVariable Long id) {
        var gathering = gatheringService.getGathering(id);
        var quorum = gatheringService.getQuorumStatus(id);
        Optional<VotingItem> openItem = votingService.getCurrentOpenItem(id);
        VotingItemResponse currentOpenItem = null;
        if (openItem.isPresent()) {
            VotingItem item = openItem.get();
            List<VotingOption> options = votingService.getOptionsForItem(item.getId());
            currentOpenItem = VotingItemResponse.from(item, options);
        }
        VotingResult displayedResult = votingService.getPinnedResult(id)
                .or(() -> votingService.getLastClosedResult(id))
                .orElse(null);
        List<VotingResult> closedResults = votingService.getAllClosedResults(id);
        return new ProjectorStateResponse(GatheringResponse.from(gathering), quorum, currentOpenItem, displayedResult, closedResults);
    }

    @PostMapping("/{id}/projector/pin/{itemId}")
    public ResponseEntity<Void> pinProjectorResult(@PathVariable Long id, @PathVariable Long itemId) {
        votingService.pinProjectorResult(id, itemId);
        return ResponseEntity.noContent().build();
    }
}
