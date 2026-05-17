package org.iecr.voting.dto;

public record ProjectorStateResponse(
        GatheringResponse gathering,
        QuorumStatus quorumStatus,
        VotingItemResponse currentOpenItem,
        VotingResult lastClosedResult,
        java.util.List<VotingResult> closedResults
) {}
