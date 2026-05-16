package org.iecr.voting.service;

import org.iecr.voting.dto.QuorumStatus;
import org.iecr.voting.entity.Gathering;
import org.iecr.voting.enums.GatheringStatus;
import org.iecr.voting.enums.VotingItemStatus;
import org.iecr.voting.exception.GatheringNotFoundException;
import org.iecr.voting.exception.InvalidGatheringStateException;
import org.iecr.voting.exception.QuorumNotMetException;
import org.iecr.voting.repository.GatheringRepository;
import org.iecr.voting.repository.GatheringVoterRepository;
import org.iecr.voting.repository.VotingItemRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GatheringServiceTest {

    @Mock
    private GatheringRepository gatheringRepository;

    @Mock
    private GatheringVoterRepository gatheringVoterRepository;

    @Mock
    private VotingItemRepository votingItemRepository;

    @Mock
    private TokenService tokenService;

    @InjectMocks
    private GatheringService gatheringService;

    private Gathering gatheringWithStatus(GatheringStatus status) {
        Gathering g = new Gathering();
        g.setName("Test");
        g.setDate(LocalDate.now());
        g.setAttendanceQuorumPct(60);
        g.setStatus(status);
        return g;
    }

    @Test
    void createGathering_savesWithSetupStatus() {
        Gathering saved = gatheringWithStatus(GatheringStatus.SETUP);
        when(gatheringRepository.save(any())).thenReturn(saved);

        Gathering result = gatheringService.createGathering("Test", LocalDate.now(), "Location", 50);

        assertThat(result.getStatus()).isEqualTo(GatheringStatus.SETUP);
        verify(gatheringRepository).save(any(Gathering.class));
    }

    @Test
    void getGathering_throwsWhenNotFound() {
        when(gatheringRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> gatheringService.getGathering(99L))
                .isInstanceOf(GatheringNotFoundException.class);
    }

    @Test
    void advanceToCheckIn_throwsWhenNotInSetup() {
        Gathering g = gatheringWithStatus(GatheringStatus.CHECK_IN);
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));

        assertThatThrownBy(() -> gatheringService.advanceToCheckIn(1L))
                .isInstanceOf(InvalidGatheringStateException.class);
    }

    @Test
    void openSession_throwsQuorumNotMet() {
        Gathering g = gatheringWithStatus(GatheringStatus.CHECK_IN);
        g.setAttendanceQuorumPct(60);
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));
        when(gatheringVoterRepository.countByGathering(g)).thenReturn(100L);
        when(gatheringVoterRepository.countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(g))
                .thenReturn(5L);

        assertThatThrownBy(() -> gatheringService.openSession(1L))
                .isInstanceOf(QuorumNotMetException.class);
    }

    @Test
    void openSession_succeedsWhenQuorumMet() {
        Gathering g = gatheringWithStatus(GatheringStatus.CHECK_IN);
        g.setAttendanceQuorumPct(60);
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));
        when(gatheringVoterRepository.countByGathering(g)).thenReturn(100L);
        when(gatheringVoterRepository.countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(g))
                .thenReturn(65L);
        when(gatheringRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        gatheringService.openSession(1L);

        assertThat(g.getStatus()).isEqualTo(GatheringStatus.IN_SESSION);
    }

    @Test
    void closeGathering_throwsWhenItemIsOpen() {
        Gathering g = gatheringWithStatus(GatheringStatus.IN_SESSION);
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));
        when(votingItemRepository.existsByGatheringAndStatus(g, VotingItemStatus.OPEN)).thenReturn(true);

        assertThatThrownBy(() -> gatheringService.closeGathering(1L))
                .isInstanceOf(InvalidGatheringStateException.class);
    }
}
