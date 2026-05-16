package org.iecr.voting.service;

import org.iecr.voting.dto.VotingResult;
import org.iecr.voting.entity.*;
import org.iecr.voting.enums.ApprovalDenominator;
import org.iecr.voting.enums.GatheringStatus;
import org.iecr.voting.enums.VotingItemStatus;
import org.iecr.voting.enums.VotingItemType;
import org.iecr.voting.exception.AlreadyVotedException;
import org.iecr.voting.exception.InvalidGatheringStateException;
import org.iecr.voting.exception.VotingNotOpenException;
import org.iecr.voting.repository.*;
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
}
