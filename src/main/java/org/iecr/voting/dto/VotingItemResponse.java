package org.iecr.voting.dto;

import org.iecr.voting.entity.VotingItem;
import org.iecr.voting.entity.VotingOption;
import org.iecr.voting.enums.ApprovalDenominator;
import org.iecr.voting.enums.TieBehavior;
import org.iecr.voting.enums.VotingItemStatus;
import org.iecr.voting.enums.VotingItemType;

import java.time.LocalDateTime;
import java.util.List;

public record VotingItemResponse(
        Long id,
        Integer sequence,
        VotingItemType type,
        String title,
        String bodyText,
        VotingItemStatus status,
        Integer approvalThresholdPct,
        ApprovalDenominator approvalDenominator,
        TieBehavior tieBehavior,
        boolean showLiveCounts,
        LocalDateTime openedAt,
        LocalDateTime closedAt,
        List<VotingOptionResponse> options
) {
    public static VotingItemResponse from(VotingItem item, List<VotingOption> options) {
        List<VotingOptionResponse> optionResponses = options.stream()
                .map(VotingOptionResponse::from)
                .toList();
        return new VotingItemResponse(
                item.getId(),
                item.getSequence(),
                item.getType(),
                item.getTitle(),
                item.getBodyText(),
                item.getStatus(),
                item.getApprovalThresholdPct(),
                item.getApprovalDenominator(),
                item.getTieBehavior(),
                item.isShowLiveCounts(),
                item.getOpenedAt(),
                item.getClosedAt(),
                optionResponses
        );
    }
}
