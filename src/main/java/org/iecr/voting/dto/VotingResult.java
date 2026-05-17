package org.iecr.voting.dto;

import org.iecr.voting.enums.TieBehavior;
import org.iecr.voting.enums.VotingItemStatus;
import org.iecr.voting.enums.VotingItemType;

import java.util.List;

/**
 * Full result snapshot for a voting item.
 *
 * <ul>
 *   <li>{@code passed} — null for POSITION type; true/false for RESOLUTION.</li>
 *   <li>{@code winnerOptionId} — option with the most votes for POSITION (null if tie).</li>
 *   <li>{@code hasTie} — true when the top two candidates share the max vote count (POSITION).</li>
 *   <li>{@code declaredWinnerId} — admin-set winner after a tie, from {@code VotingItem.declaredWinner}.</li>
 * </ul>
 */
public record VotingResult(
        Long itemId,
        VotingItemType type,
        String title,
        String bodyText,
        VotingItemStatus status,
        List<OptionCount> optionCounts,
        int totalVotesCast,
        int membersPresent,
        Boolean passed,
        Long winnerOptionId,
        boolean hasTie,
        Long declaredWinnerId,
        TieBehavior tieBehavior
) {
}
