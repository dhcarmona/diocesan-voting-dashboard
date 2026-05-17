package org.iecr.voting.controller;

import org.iecr.voting.dto.*;
import org.iecr.voting.entity.VotingItem;
import org.iecr.voting.entity.VotingOption;
import org.iecr.voting.exception.VotingItemNotFoundException;
import org.iecr.voting.service.VotingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/gatherings/{gatheringId}/items")
public class VotingItemController {

    private final VotingService votingService;

    public VotingItemController(VotingService votingService) {
        this.votingService = votingService;
    }

    @PostMapping
    public ResponseEntity<VotingItemResponse> createVotingItem(@PathVariable Long gatheringId,
                                                                @Valid @RequestBody CreateVotingItemRequest request) {
        VotingItem item = votingService.addVotingItem(
                gatheringId,
                request.type(),
                request.title(),
                request.bodyText(),
                request.approvalThresholdPct(),
                request.approvalDenominator(),
                request.tieBehavior(),
                request.showLiveCounts()
        );
        List<VotingOption> options = request.options().stream()
                .map(opt -> votingService.addOption(item.getId(), opt.label(), opt.isAffirmative(), opt.color()))
                .toList();
        URI location = URI.create("/api/gatherings/" + gatheringId + "/items/" + item.getId());
        return ResponseEntity.created(location).body(VotingItemResponse.from(item, options));
    }

    @GetMapping
    public List<VotingItemResponse> listVotingItems(@PathVariable Long gatheringId) {
        return votingService.getItemsForGathering(gatheringId).stream()
                .map(item -> VotingItemResponse.from(item, votingService.getOptionsForItem(item.getId())))
                .toList();
    }

    @GetMapping("/{itemId}")
    public VotingItemResponse getVotingItem(@PathVariable Long gatheringId, @PathVariable Long itemId) {
        VotingItem item = votingService.getItemsForGathering(gatheringId).stream()
                .filter(i -> i.getId().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new VotingItemNotFoundException(itemId));
        List<VotingOption> options = votingService.getOptionsForItem(itemId);
        return VotingItemResponse.from(item, options);
    }

    @PostMapping("/{itemId}/open")
    public VotingItemResponse openVotingItem(@PathVariable Long gatheringId, @PathVariable Long itemId) {
        VotingItem item = votingService.openVotingItem(itemId);
        List<VotingOption> options = votingService.getOptionsForItem(itemId);
        return VotingItemResponse.from(item, options);
    }

    @PostMapping("/{itemId}/close")
    public VotingItemResponse closeVotingItem(@PathVariable Long gatheringId, @PathVariable Long itemId) {
        VotingItem item = votingService.closeVotingItem(itemId);
        List<VotingOption> options = votingService.getOptionsForItem(itemId);
        return VotingItemResponse.from(item, options);
    }

    @PostMapping("/{itemId}/restart")
    public VotingItemResponse restartVotingItem(@PathVariable Long gatheringId, @PathVariable Long itemId) {
        VotingItem item = votingService.restartVotingItem(itemId);
        List<VotingOption> options = votingService.getOptionsForItem(itemId);
        return VotingItemResponse.from(item, options);
    }

    @GetMapping("/{itemId}/results")
    public VotingResult getResults(@PathVariable Long gatheringId, @PathVariable Long itemId) {
        return votingService.getResults(itemId);
    }

    @PostMapping("/{itemId}/declare-winner")
    public ResponseEntity<Void> declareTieWinner(@PathVariable Long gatheringId,
                                                  @PathVariable Long itemId,
                                                  @Valid @RequestBody DeclareWinnerRequest request) {
        votingService.declareTieWinner(itemId, request.optionId());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{itemId}")
    public VotingItemResponse updateVotingItem(@PathVariable Long gatheringId, @PathVariable Long itemId,
                                                @Valid @RequestBody CreateVotingItemRequest request) {
        VotingItem item = votingService.updateVotingItem(itemId, request.type(), request.title(),
                request.bodyText(), request.approvalThresholdPct(), request.approvalDenominator(),
                request.tieBehavior(), request.options());
        List<VotingOption> options = votingService.getOptionsForItem(itemId);
        return VotingItemResponse.from(item, options);
    }

    @DeleteMapping("/{itemId}")
    public ResponseEntity<Void> deleteVotingItem(@PathVariable Long gatheringId, @PathVariable Long itemId) {
        votingService.deleteVotingItem(itemId);
        return ResponseEntity.noContent().build();
    }
}
