package org.iecr.voting.service;

import org.iecr.voting.dto.GatheringEvent;
import org.iecr.voting.dto.QuorumStatus;
import org.iecr.voting.dto.VoteCountUpdate;
import org.iecr.voting.dto.VotingResult;
import org.iecr.voting.entity.VotingItem;
import org.iecr.voting.enums.GatheringEventType;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class VotingEventPublisher {

    private final SimpMessagingTemplate messagingTemplate;

    public VotingEventPublisher(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void publishQuorumUpdate(Long gatheringId, QuorumStatus quorumStatus, GatheringEventType type) {
        publish(gatheringId, new GatheringEvent(type, gatheringId, quorumStatus));
    }

    public void publishItemOpened(Long gatheringId, VotingItem item) {
        Map<String, Object> payload = Map.of(
                "id", item.getId(),
                "title", item.getTitle(),
                "type", item.getType(),
                "status", item.getStatus()
        );
        publish(gatheringId, new GatheringEvent(GatheringEventType.ITEM_OPENED, gatheringId, payload));
    }

    public void publishItemClosed(Long gatheringId, VotingResult result) {
        publish(gatheringId, new GatheringEvent(GatheringEventType.ITEM_CLOSED, gatheringId, result));
    }

    public void publishVoteReceived(Long gatheringId, Long itemId, int totalVotes, int membersPresent) {
        VoteCountUpdate update = new VoteCountUpdate(itemId, totalVotes, membersPresent);
        publish(gatheringId, new GatheringEvent(GatheringEventType.VOTE_RECEIVED, gatheringId, update));
    }

    public void publishSessionOpened(Long gatheringId) {
        publish(gatheringId, new GatheringEvent(GatheringEventType.SESSION_OPENED, gatheringId, null));
    }

    public void publishSessionClosed(Long gatheringId) {
        publish(gatheringId, new GatheringEvent(GatheringEventType.SESSION_CLOSED, gatheringId, null));
    }

    public void publishResultPinned(Long gatheringId, Long itemId) {
        publish(gatheringId, new GatheringEvent(GatheringEventType.RESULT_PINNED, gatheringId, Map.of("itemId", itemId)));
    }

    private void publish(Long gatheringId, GatheringEvent event) {
        try {
            messagingTemplate.convertAndSend("/topic/gathering/" + gatheringId, event);
        } catch (Exception e) {
            // Ignore - WebSocket broker may not be available in all environments
        }
    }
}
