package org.iecr.voting.service;

import org.iecr.voting.dto.AddOptionRequest;
import org.iecr.voting.dto.VotingResult;
import org.iecr.voting.entity.*;
import org.iecr.voting.enums.ApprovalDenominator;
import org.iecr.voting.enums.GatheringStatus;
import org.iecr.voting.enums.TieBehavior;
import org.iecr.voting.enums.VotingItemStatus;
import org.iecr.voting.enums.VotingItemType;
import org.iecr.voting.exception.AlreadyVotedException;
import org.iecr.voting.exception.InvalidGatheringStateException;
import org.iecr.voting.exception.QuorumNotMetException;
import org.iecr.voting.exception.VotingNotOpenException;
import org.iecr.voting.repository.*;
import org.iecr.voting.service.VotingEventPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VotingServiceTest {

    @Mock
    private VotingItemRepository votingItemRepository;
    @Mock
    private VotingOptionRepository votingOptionRepository;
    @Mock
    private VoterParticipationRepository voterParticipationRepository;
    @Mock
    private VoteRepository voteRepository;
    @Mock
    private GatheringVoterRepository gatheringVoterRepository;
    @Mock
    private GatheringRepository gatheringRepository;

    @Mock
    private VotingEventPublisher votingEventPublisher;

    @InjectMocks
    private VotingService votingService;

    // ---- helpers ----

    private Gathering gathering(Long id, GatheringStatus status) {
        Gathering g = new Gathering();
        g.setAttendanceQuorumPct(50);
        g.setStatus(status);
        setId(g, id);
        return g;
    }

    private VotingItem item(Long id, VotingItemStatus status, VotingItemType type, Gathering g) {
        VotingItem item = new VotingItem();
        item.setGathering(g);
        item.setStatus(status);
        item.setType(type);
        item.setTitle("Test Item");
        item.setSequence(1);
        if (type == VotingItemType.RESOLUTION) {
            item.setApprovalThresholdPct(50);
            item.setApprovalDenominator(ApprovalDenominator.VOTES_CAST);
        }
        setId(item, id);
        return item;
    }

    private VotingOption option(Long id, VotingItem item, boolean affirmative) {
        VotingOption opt = new VotingOption();
        opt.setVotingItem(item);
        opt.setLabel("Option");
        opt.setSequence(1);
        opt.setAffirmative(affirmative);
        setId(opt, id);
        return opt;
    }

    private GatheringVoter voter(Long id, Gathering g) {
        GatheringVoter v = new GatheringVoter();
        v.setGathering(g);
        v.setToken("tok");
        v.setBackupCode("CODE");
        v.setFullName("Voter");
        setId(v, id);
        return v;
    }

    /** Sets the id field on an entity via reflection (JPA-managed field). */
    private void setId(Object entity, Long id) {
        try {
            java.lang.reflect.Field f = entity.getClass().getDeclaredField("id");
            f.setAccessible(true);
            f.set(entity, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    // ---- submitVote tests ----

    @Test
    void submitVote_savesVoteAndParticipation() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem item = item(10L, VotingItemStatus.OPEN, VotingItemType.RESOLUTION, g);
        VotingOption opt = option(100L, item, true);
        GatheringVoter v = voter(5L, g);

        when(gatheringVoterRepository.findByToken("tok")).thenReturn(Optional.of(v));
        when(votingOptionRepository.findById(100L)).thenReturn(Optional.of(opt));
        when(voterParticipationRepository.existsByGatheringVoterAndVotingItem(v, item)).thenReturn(false);
        when(voteRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(voterParticipationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        votingService.submitVote("tok", 100L);

        verify(voteRepository).save(any(Vote.class));
        verify(voterParticipationRepository).save(any(VoterParticipation.class));
    }

    @Test
    void submitVote_throwsWhenItemNotOpen() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem item = item(10L, VotingItemStatus.CLOSED, VotingItemType.RESOLUTION, g);
        VotingOption opt = option(100L, item, false);
        GatheringVoter v = voter(5L, g);

        when(gatheringVoterRepository.findByToken("tok")).thenReturn(Optional.of(v));
        when(votingOptionRepository.findById(100L)).thenReturn(Optional.of(opt));

        assertThatThrownBy(() -> votingService.submitVote("tok", 100L))
                .isInstanceOf(VotingNotOpenException.class);
    }

    @Test
    void submitVote_throwsWhenAlreadyVoted() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem item = item(10L, VotingItemStatus.OPEN, VotingItemType.RESOLUTION, g);
        VotingOption opt = option(100L, item, false);
        GatheringVoter v = voter(5L, g);

        when(gatheringVoterRepository.findByToken("tok")).thenReturn(Optional.of(v));
        when(votingOptionRepository.findById(100L)).thenReturn(Optional.of(opt));
        when(voterParticipationRepository.existsByGatheringVoterAndVotingItem(v, item)).thenReturn(true);

        assertThatThrownBy(() -> votingService.submitVote("tok", 100L))
                .isInstanceOf(AlreadyVotedException.class);
    }

    @Test
    void submitVote_throwsWhenVoterGatheringMismatch() {
        Gathering g1 = gathering(1L, GatheringStatus.IN_SESSION);
        Gathering g2 = gathering(2L, GatheringStatus.IN_SESSION);
        VotingItem item = item(10L, VotingItemStatus.OPEN, VotingItemType.RESOLUTION, g1);
        VotingOption opt = option(100L, item, false);
        GatheringVoter v = voter(5L, g2); // voter belongs to different gathering

        when(gatheringVoterRepository.findByToken("tok")).thenReturn(Optional.of(v));
        when(votingOptionRepository.findById(100L)).thenReturn(Optional.of(opt));

        assertThatThrownBy(() -> votingService.submitVote("tok", 100L))
                .isInstanceOf(InvalidGatheringStateException.class)
                .hasMessageContaining("gathering");
    }

    // ---- getResults tests ----

    @Test
    void getResults_calculatesResolutionPassed_votesCastDenominator() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem item = item(10L, VotingItemStatus.CLOSED, VotingItemType.RESOLUTION, g);
        item.setApprovalThresholdPct(50);
        item.setApprovalDenominator(ApprovalDenominator.VOTES_CAST);

        VotingOption yesOpt = option(1L, item, true);
        VotingOption noOpt = option(2L, item, false);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(item));
        when(votingOptionRepository.findByVotingItemOrderBySequenceAsc(item)).thenReturn(List.of(yesOpt, noOpt));
        when(voteRepository.countByVotingItem(item)).thenReturn(10L);
        when(voteRepository.countByVotingOption(yesOpt)).thenReturn(6L);
        when(voteRepository.countByVotingOption(noOpt)).thenReturn(4L);
        when(gatheringVoterRepository.countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(g))
                .thenReturn(10L);

        VotingResult result = votingService.getResults(10L);

        assertThat(result.passed()).isTrue();
        assertThat(result.totalVotesCast()).isEqualTo(10);
    }

    @Test
    void getResults_calculatesResolutionFailed_membersPresentDenominator() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem item = item(10L, VotingItemStatus.CLOSED, VotingItemType.RESOLUTION, g);
        item.setApprovalThresholdPct(50);
        item.setApprovalDenominator(ApprovalDenominator.MEMBERS_PRESENT);

        VotingOption yesOpt = option(1L, item, true);
        VotingOption noOpt = option(2L, item, false);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(item));
        when(votingOptionRepository.findByVotingItemOrderBySequenceAsc(item)).thenReturn(List.of(yesOpt, noOpt));
        when(voteRepository.countByVotingItem(item)).thenReturn(10L); // only 10 of 10 present voted — but denominator is members present
        when(voteRepository.countByVotingOption(yesOpt)).thenReturn(4L);
        when(voteRepository.countByVotingOption(noOpt)).thenReturn(6L);
        when(gatheringVoterRepository.countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(g))
                .thenReturn(10L); // 10 present → 4/10 = 40% < 50% → failed

        VotingResult result = votingService.getResults(10L);

        assertThat(result.passed()).isFalse();
    }

    @Test
    void getResults_detectsTie_forPositionVote() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem item = item(10L, VotingItemStatus.CLOSED, VotingItemType.POSITION, g);

        VotingOption optA = option(1L, item, false);
        VotingOption optB = option(2L, item, false);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(item));
        when(votingOptionRepository.findByVotingItemOrderBySequenceAsc(item)).thenReturn(List.of(optA, optB));
        when(voteRepository.countByVotingItem(item)).thenReturn(10L);
        when(voteRepository.countByVotingOption(optA)).thenReturn(5L);
        when(voteRepository.countByVotingOption(optB)).thenReturn(5L);
        when(gatheringVoterRepository.countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(g))
                .thenReturn(10L);

        VotingResult result = votingService.getResults(10L);

        assertThat(result.hasTie()).isTrue();
        assertThat(result.winnerOptionId()).isNull();
    }

    @Test
    void getResults_picksWinner_forPositionVote() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem item = item(10L, VotingItemStatus.CLOSED, VotingItemType.POSITION, g);

        VotingOption optA = option(1L, item, false);
        VotingOption optB = option(2L, item, false);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(item));
        when(votingOptionRepository.findByVotingItemOrderBySequenceAsc(item)).thenReturn(List.of(optA, optB));
        when(voteRepository.countByVotingItem(item)).thenReturn(13L);
        when(voteRepository.countByVotingOption(optA)).thenReturn(8L);
        when(voteRepository.countByVotingOption(optB)).thenReturn(5L);
        when(gatheringVoterRepository.countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(g))
                .thenReturn(13L);

        VotingResult result = votingService.getResults(10L);

        assertThat(result.hasTie()).isFalse();
        assertThat(result.winnerOptionId()).isEqualTo(1L);
    }

    // ---- addVotingItem tests ----

    @Test
    void addVotingItem_savesPendingItem() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));
        when(votingItemRepository.findByGatheringOrderBySequenceAsc(g)).thenReturn(List.of());
        when(votingItemRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        VotingItem result = votingService.addVotingItem(1L, VotingItemType.POSITION, "Test Title",
                null, null, null, null, false);

        assertThat(result.getStatus()).isEqualTo(VotingItemStatus.PENDING);
        assertThat(result.getSequence()).isEqualTo(1);
    }

    @Test
    void addVotingItem_throwsForResolutionWithoutThreshold() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));

        assertThatThrownBy(() -> votingService.addVotingItem(1L, VotingItemType.RESOLUTION, "Test",
                null, null, null, null, false))
                .isInstanceOf(InvalidGatheringStateException.class);
    }

    // ---- addOption tests ----

    @Test
    void addOption_savesOptionWithCorrectSequence() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem votingItem = item(10L, VotingItemStatus.PENDING, VotingItemType.POSITION, g);

        VotingOption opt1 = option(1L, votingItem, false);
        opt1.setSequence(1);
        VotingOption opt2 = option(2L, votingItem, false);
        opt2.setSequence(2);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(votingItem));
        when(votingOptionRepository.findByVotingItemOrderBySequenceAsc(votingItem))
                .thenReturn(List.of(opt1, opt2));
        when(votingOptionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        VotingOption result = votingService.addOption(10L, "Third Option", false, null);

        assertThat(result.getSequence()).isEqualTo(3);
    }

    // ---- openVotingItem tests ----

    @Test
    void openVotingItem_throwsWhenAnotherItemIsOpen() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem votingItem = item(10L, VotingItemStatus.PENDING, VotingItemType.POSITION, g);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(votingItem));
        when(votingItemRepository.existsByGatheringAndStatus(g, VotingItemStatus.OPEN)).thenReturn(true);

        assertThatThrownBy(() -> votingService.openVotingItem(10L))
                .isInstanceOf(InvalidGatheringStateException.class);
    }

    @Test
    void openVotingItem_throwsWhenQuorumNotMet() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        g.setAttendanceQuorumPct(50);
        VotingItem votingItem = item(10L, VotingItemStatus.PENDING, VotingItemType.POSITION, g);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(votingItem));
        when(votingItemRepository.existsByGatheringAndStatus(g, VotingItemStatus.OPEN)).thenReturn(false);
        when(gatheringVoterRepository.countByGathering(g)).thenReturn(10L);
        when(gatheringVoterRepository.countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(g))
                .thenReturn(4L); // 4 < ceil(10 * 50 / 100.0) = 5

        assertThatThrownBy(() -> votingService.openVotingItem(10L))
                .isInstanceOf(QuorumNotMetException.class);
    }

    // ---- closeVotingItem tests ----

    @Test
    void closeVotingItem_throwsWhenItemNotOpen() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem votingItem = item(10L, VotingItemStatus.PENDING, VotingItemType.POSITION, g);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(votingItem));

        assertThatThrownBy(() -> votingService.closeVotingItem(10L))
                .isInstanceOf(VotingNotOpenException.class);
    }

    // ---- declareTieWinner tests ----

    @Test
    void declareTieWinner_setsWinner() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem votingItem = item(10L, VotingItemStatus.CLOSED, VotingItemType.POSITION, g);
        VotingOption opt = option(100L, votingItem, false);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(votingItem));
        when(votingOptionRepository.findById(100L)).thenReturn(Optional.of(opt));
        when(votingItemRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        votingService.declareTieWinner(10L, 100L);

        assertThat(votingItem.getDeclaredWinner()).isEqualTo(opt);
        verify(votingItemRepository).save(votingItem);
    }

    @Test
    void declareTieWinner_throwsWhenOptionBelongsToWrongItem() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem item10 = item(10L, VotingItemStatus.CLOSED, VotingItemType.POSITION, g);
        VotingItem item20 = item(20L, VotingItemStatus.CLOSED, VotingItemType.POSITION, g);
        VotingOption opt = option(100L, item20, false); // belongs to item20, not item10

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(item10));
        when(votingOptionRepository.findById(100L)).thenReturn(Optional.of(opt));

        assertThatThrownBy(() -> votingService.declareTieWinner(10L, 100L))
                .isInstanceOf(InvalidGatheringStateException.class);
    }

    // ---- projector pin tests ----

    @Test
    void closeVotingItem_clearsPinnedProjectorPin() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem closedItem20 = item(20L, VotingItemStatus.CLOSED, VotingItemType.POSITION, g);
        VotingItem openItem10 = item(10L, VotingItemStatus.OPEN, VotingItemType.POSITION, g);

        // Pin item 20 for gathering 1
        when(votingItemRepository.findById(20L)).thenReturn(Optional.of(closedItem20));
        votingService.pinProjectorResult(1L, 20L);

        // Now close item 10 — this should clear the pin
        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(openItem10));
        when(votingItemRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(votingOptionRepository.findByVotingItemOrderBySequenceAsc(openItem10)).thenReturn(List.of());
        when(voteRepository.countByVotingItem(openItem10)).thenReturn(0L);
        when(gatheringVoterRepository.countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(g)).thenReturn(4L);

        votingService.closeVotingItem(10L);

        assertThat(votingService.getPinnedResult(1L)).isEmpty();
    }

    @Test
    void getPinnedResult_returnsEmpty_whenNoPinSet() {
        assertThat(votingService.getPinnedResult(999L)).isEmpty();
    }

    @Test
    void getPinnedResult_returnsResult_whenPinned() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem closedItem = item(10L, VotingItemStatus.CLOSED, VotingItemType.RESOLUTION, g);
        VotingOption opt1 = option(1L, closedItem, true);
        VotingOption opt2 = option(2L, closedItem, false);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(closedItem));
        when(votingOptionRepository.findByVotingItemOrderBySequenceAsc(closedItem)).thenReturn(List.of(opt1, opt2));
        when(voteRepository.countByVotingItem(closedItem)).thenReturn(4L);
        when(voteRepository.countByVotingOption(opt1)).thenReturn(3L);
        when(voteRepository.countByVotingOption(opt2)).thenReturn(1L);
        when(gatheringVoterRepository.countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(g)).thenReturn(4L);

        votingService.pinProjectorResult(1L, 10L);

        Optional<VotingResult> result = votingService.getPinnedResult(1L);

        assertThat(result).isPresent();
        assertThat(result.get().itemId()).isEqualTo(10L);
    }

    @Test
    void getLastClosedResult_delegatesToCorrectRepoMethod() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));
        when(votingItemRepository.findTopByGatheringAndStatusOrderByClosedAtDesc(g, VotingItemStatus.CLOSED))
                .thenReturn(Optional.empty());

        Optional<VotingResult> result = votingService.getLastClosedResult(1L);

        assertThat(result).isEmpty();
        verify(votingItemRepository).findTopByGatheringAndStatusOrderByClosedAtDesc(g, VotingItemStatus.CLOSED);
    }

    // ---- option color tests ----

    @Test
    void addOption_persistsColor() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem votingItem = item(10L, VotingItemStatus.PENDING, VotingItemType.RESOLUTION, g);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(votingItem));
        when(votingOptionRepository.findByVotingItemOrderBySequenceAsc(votingItem)).thenReturn(List.of());
        when(votingOptionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        VotingOption saved = votingService.addOption(10L, "Yes", true, "green");

        assertThat(saved.getColor()).isEqualTo("green");
    }

    @Test
    void getResults_includesOptionColorInOptionCount() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem closedItem = item(10L, VotingItemStatus.CLOSED, VotingItemType.RESOLUTION, g);

        VotingOption opt1 = option(1L, closedItem, true);
        opt1.setColor("green");
        VotingOption opt2 = option(2L, closedItem, false);
        opt2.setColor("red");

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(closedItem));
        when(votingOptionRepository.findByVotingItemOrderBySequenceAsc(closedItem)).thenReturn(List.of(opt1, opt2));
        when(voteRepository.countByVotingItem(closedItem)).thenReturn(4L);
        when(voteRepository.countByVotingOption(opt1)).thenReturn(3L);
        when(voteRepository.countByVotingOption(opt2)).thenReturn(1L);
        when(gatheringVoterRepository.countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(g)).thenReturn(4L);

        VotingResult result = votingService.getResults(10L);

        assertThat(result.optionCounts().get(0).color()).isEqualTo("green");
        assertThat(result.optionCounts().get(1).color()).isEqualTo("red");
    }

    @Test
    void getResults_includesBodyText() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem closedItem = item(10L, VotingItemStatus.CLOSED, VotingItemType.RESOLUTION, g);
        closedItem.setBodyText("Test motion text");

        VotingOption opt = option(1L, closedItem, true);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(closedItem));
        when(votingOptionRepository.findByVotingItemOrderBySequenceAsc(closedItem)).thenReturn(List.of(opt));
        when(voteRepository.countByVotingItem(closedItem)).thenReturn(1L);
        when(voteRepository.countByVotingOption(opt)).thenReturn(1L);
        when(gatheringVoterRepository.countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(g)).thenReturn(1L);

        VotingResult result = votingService.getResults(10L);

        assertThat(result.bodyText()).isEqualTo("Test motion text");
    }

    // ---- getCurrentOpenItem / getOptionsForItem tests ----

    @Test
    void getCurrentOpenItem_returnsEmpty() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));
        when(votingItemRepository.findByGatheringAndStatus(g, VotingItemStatus.OPEN))
                .thenReturn(Optional.empty());

        Optional<VotingItem> result = votingService.getCurrentOpenItem(1L);

        assertThat(result).isEmpty();
    }

    @Test
    void getOptionsForItem_returnsList() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem votingItem = item(10L, VotingItemStatus.OPEN, VotingItemType.RESOLUTION, g);
        VotingOption opt1 = option(1L, votingItem, true);
        VotingOption opt2 = option(2L, votingItem, false);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(votingItem));
        when(votingOptionRepository.findByVotingItemOrderBySequenceAsc(votingItem))
                .thenReturn(List.of(opt1, opt2));

        List<VotingOption> result = votingService.getOptionsForItem(10L);

        assertThat(result).hasSize(2);
    }

    // ---- openVotingItem tests ----

    @Test
    void openVotingItem_succeeds() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem votingItem = item(10L, VotingItemStatus.PENDING, VotingItemType.RESOLUTION, g);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(votingItem));
        when(votingItemRepository.existsByGatheringAndStatus(g, VotingItemStatus.OPEN)).thenReturn(false);
        when(gatheringVoterRepository.countByGathering(g)).thenReturn(10L);
        when(gatheringVoterRepository.countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(g))
                .thenReturn(8L);
        when(votingItemRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        VotingItem result = votingService.openVotingItem(10L);

        assertThat(result.getStatus()).isEqualTo(VotingItemStatus.OPEN);
    }

    @Test
    void openVotingItem_throwsWhenGatheringNotInSession() {
        Gathering g = gathering(1L, GatheringStatus.CHECK_IN);
        VotingItem votingItem = item(10L, VotingItemStatus.PENDING, VotingItemType.RESOLUTION, g);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(votingItem));

        assertThatThrownBy(() -> votingService.openVotingItem(10L))
                .isInstanceOf(InvalidGatheringStateException.class);
    }

    // ---- restartVotingItem tests ----

    @Test
    void restartVotingItem_success() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem votingItem = item(10L, VotingItemStatus.CLOSED, VotingItemType.RESOLUTION, g);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(votingItem));
        when(votingItemRepository.existsByGatheringAndStatus(g, VotingItemStatus.OPEN)).thenReturn(false);
        when(votingItemRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        VotingItem result = votingService.restartVotingItem(10L);

        assertThat(result.getStatus()).isEqualTo(VotingItemStatus.OPEN);
        assertThat(result.getClosedAt()).isNull();
        assertThat(result.getDeclaredWinner()).isNull();
        verify(voteRepository).deleteByVotingItem(votingItem);
        verify(voterParticipationRepository).deleteByVotingItem(votingItem);
    }

    @Test
    void restartVotingItem_throwsWhenNotClosed() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem votingItem = item(10L, VotingItemStatus.OPEN, VotingItemType.RESOLUTION, g);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(votingItem));

        assertThatThrownBy(() -> votingService.restartVotingItem(10L))
                .isInstanceOf(InvalidGatheringStateException.class)
                .hasMessageContaining("CLOSED");
    }

    @Test
    void restartVotingItem_throwsWhenAnotherItemOpen() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem votingItem = item(10L, VotingItemStatus.CLOSED, VotingItemType.RESOLUTION, g);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(votingItem));
        when(votingItemRepository.existsByGatheringAndStatus(g, VotingItemStatus.OPEN)).thenReturn(true);

        assertThatThrownBy(() -> votingService.restartVotingItem(10L))
                .isInstanceOf(InvalidGatheringStateException.class)
                .hasMessageContaining("already open");
    }

    // ---- updateVotingItem tests ----

    @Test
    void updateVotingItem_success() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem votingItem = item(10L, VotingItemStatus.PENDING, VotingItemType.RESOLUTION, g);
        VotingOption existingOpt = option(1L, votingItem, true);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(votingItem));
        when(votingOptionRepository.findByVotingItemOrderBySequenceAsc(votingItem))
                .thenReturn(List.of(existingOpt));
        when(votingOptionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(votingItemRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        List<AddOptionRequest> newOptions = List.of(
                new AddOptionRequest("Yes", true, "green"),
                new AddOptionRequest("No", false, "red")
        );
        VotingItem result = votingService.updateVotingItem(10L, VotingItemType.RESOLUTION, "Updated Title",
                "New body", 60, ApprovalDenominator.VOTES_CAST, TieBehavior.STRICT_MAJORITY, newOptions);

        assertThat(result.getTitle()).isEqualTo("Updated Title");
        assertThat(result.getApprovalThresholdPct()).isEqualTo(60);
        verify(votingOptionRepository).deleteAll(List.of(existingOpt));
    }

    @Test
    void updateVotingItem_throwsWhenNotPending() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem votingItem = item(10L, VotingItemStatus.OPEN, VotingItemType.RESOLUTION, g);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(votingItem));

        assertThatThrownBy(() -> votingService.updateVotingItem(10L, VotingItemType.RESOLUTION,
                "T", null, 50, ApprovalDenominator.VOTES_CAST, TieBehavior.STRICT_MAJORITY, List.of()))
                .isInstanceOf(InvalidGatheringStateException.class)
                .hasMessageContaining("PENDING");
    }

    // ---- deleteVotingItem tests ----

    @Test
    void deleteVotingItem_success() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem votingItem = item(10L, VotingItemStatus.PENDING, VotingItemType.RESOLUTION, g);
        VotingOption opt = option(1L, votingItem, true);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(votingItem));
        when(votingOptionRepository.findByVotingItemOrderBySequenceAsc(votingItem))
                .thenReturn(List.of(opt));

        votingService.deleteVotingItem(10L);

        verify(votingOptionRepository).deleteAll(List.of(opt));
        verify(votingItemRepository).delete(votingItem);
    }

    @Test
    void deleteVotingItem_throwsWhenNotPending() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem votingItem = item(10L, VotingItemStatus.CLOSED, VotingItemType.RESOLUTION, g);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(votingItem));

        assertThatThrownBy(() -> votingService.deleteVotingItem(10L))
                .isInstanceOf(InvalidGatheringStateException.class)
                .hasMessageContaining("PENDING");
    }

    // ---- getAllClosedResults tests ----

    @Test
    void getAllClosedResults_returnsOnlyClosedItems() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem closedItem = item(10L, VotingItemStatus.CLOSED, VotingItemType.RESOLUTION, g);
        VotingItem pendingItem = item(11L, VotingItemStatus.PENDING, VotingItemType.RESOLUTION, g);
        VotingOption opt = option(1L, closedItem, true);

        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));
        when(votingItemRepository.findByGatheringOrderBySequenceAsc(g))
                .thenReturn(List.of(closedItem, pendingItem));
        // getResults() calls findById internally
        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(closedItem));
        when(votingOptionRepository.findByVotingItemOrderBySequenceAsc(closedItem))
                .thenReturn(List.of(opt));
        when(voteRepository.countByVotingItem(closedItem)).thenReturn(5L);
        when(voteRepository.countByVotingOption(opt)).thenReturn(5L);
        when(gatheringVoterRepository.countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(g))
                .thenReturn(10L);

        List<VotingResult> results = votingService.getAllClosedResults(1L);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).itemId()).isEqualTo(10L);
    }

    // ---- getResults RESOLUTION with CHAIR_CASTING_VOTE tie behavior ----

    @Test
    void getResults_resolution_chairCastingVote_hasTieWhenTiedAtThreshold() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem votingItem = item(10L, VotingItemStatus.CLOSED, VotingItemType.RESOLUTION, g);
        votingItem.setApprovalThresholdPct(50);
        votingItem.setApprovalDenominator(ApprovalDenominator.VOTES_CAST);
        votingItem.setTieBehavior(TieBehavior.CHAIR_CASTING_VOTE);

        VotingOption yesOpt = option(1L, votingItem, true);
        VotingOption noOpt = option(2L, votingItem, false);

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(votingItem));
        when(votingOptionRepository.findByVotingItemOrderBySequenceAsc(votingItem))
                .thenReturn(List.of(yesOpt, noOpt));
        when(voteRepository.countByVotingItem(votingItem)).thenReturn(10L);
        when(voteRepository.countByVotingOption(yesOpt)).thenReturn(5L); // exactly 50%
        when(voteRepository.countByVotingOption(noOpt)).thenReturn(5L);
        when(gatheringVoterRepository.countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(g))
                .thenReturn(10L);

        VotingResult result = votingService.getResults(10L);

        assertThat(result.hasTie()).isTrue();
        assertThat(result.passed()).isNull(); // not resolved yet
    }

    @Test
    void getResults_resolution_chairCastingVote_resolvedAfterDeclaration() {
        Gathering g = gathering(1L, GatheringStatus.IN_SESSION);
        VotingItem votingItem = item(10L, VotingItemStatus.CLOSED, VotingItemType.RESOLUTION, g);
        votingItem.setApprovalThresholdPct(50);
        votingItem.setApprovalDenominator(ApprovalDenominator.VOTES_CAST);
        votingItem.setTieBehavior(TieBehavior.CHAIR_CASTING_VOTE);
        VotingOption yesOpt = option(1L, votingItem, true);
        VotingOption noOpt = option(2L, votingItem, false);
        votingItem.setDeclaredWinner(yesOpt); // chair voted yes

        when(votingItemRepository.findById(10L)).thenReturn(Optional.of(votingItem));
        when(votingOptionRepository.findByVotingItemOrderBySequenceAsc(votingItem))
                .thenReturn(List.of(yesOpt, noOpt));
        when(voteRepository.countByVotingItem(votingItem)).thenReturn(10L);
        when(voteRepository.countByVotingOption(yesOpt)).thenReturn(5L);
        when(voteRepository.countByVotingOption(noOpt)).thenReturn(5L);
        when(gatheringVoterRepository.countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(g))
                .thenReturn(10L);

        VotingResult result = votingService.getResults(10L);

        assertThat(result.hasTie()).isTrue();
        assertThat(result.passed()).isTrue(); // declared winner is affirmative
    }
}
