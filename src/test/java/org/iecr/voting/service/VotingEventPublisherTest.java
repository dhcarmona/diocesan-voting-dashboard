package org.iecr.voting.service;

import org.iecr.voting.dto.GatheringEvent;
import org.iecr.voting.dto.QuorumStatus;
import org.iecr.voting.entity.Gathering;
import org.iecr.voting.entity.VotingItem;
import org.iecr.voting.enums.GatheringEventType;
import org.iecr.voting.enums.VotingItemStatus;
import org.iecr.voting.enums.VotingItemType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class VotingEventPublisherTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private VotingEventPublisher votingEventPublisher;

    @Test
    void publishQuorumUpdate_sendsToCorrectTopic() {
        QuorumStatus quorumStatus = new QuorumStatus(100, 65, 60, true);

        votingEventPublisher.publishQuorumUpdate(1L, quorumStatus, GatheringEventType.VOTER_CHECKED_IN);

        ArgumentCaptor<GatheringEvent> eventCaptor = ArgumentCaptor.forClass(GatheringEvent.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/gathering/1"), eventCaptor.capture());
        GatheringEvent event = eventCaptor.getValue();
        assertThat(event.getType()).isEqualTo(GatheringEventType.VOTER_CHECKED_IN);
        assertThat(event.getGatheringId()).isEqualTo(1L);
        assertThat(event.getPayload()).isEqualTo(quorumStatus);
    }

    @Test
    void publishItemOpened_sendsToCorrectTopic() {
        Gathering gathering = new Gathering();
        gathering.setName("Test");
        gathering.setAttendanceQuorumPct(60);

        VotingItem item = new VotingItem();
        item.setGathering(gathering);
        item.setTitle("Test Item");
        item.setType(VotingItemType.RESOLUTION);
        item.setStatus(VotingItemStatus.OPEN);
        item.setSequence(1);
        try {
            var f = VotingItem.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(item, 10L);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        votingEventPublisher.publishItemOpened(2L, item);

        ArgumentCaptor<GatheringEvent> eventCaptor = ArgumentCaptor.forClass(GatheringEvent.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/gathering/2"), eventCaptor.capture());
        GatheringEvent event = eventCaptor.getValue();
        assertThat(event.getType()).isEqualTo(GatheringEventType.ITEM_OPENED);
        assertThat(event.getGatheringId()).isEqualTo(2L);
    }

    @Test
    void publishVoteReceived_sendsToCorrectTopic() {
        votingEventPublisher.publishVoteReceived(3L, 10L, 5, 20);

        ArgumentCaptor<GatheringEvent> eventCaptor = ArgumentCaptor.forClass(GatheringEvent.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/gathering/3"), eventCaptor.capture());
        GatheringEvent event = eventCaptor.getValue();
        assertThat(event.getType()).isEqualTo(GatheringEventType.VOTE_RECEIVED);
        assertThat(event.getGatheringId()).isEqualTo(3L);
    }
}
