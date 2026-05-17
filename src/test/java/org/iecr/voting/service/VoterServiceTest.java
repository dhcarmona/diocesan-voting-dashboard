package org.iecr.voting.service;

import org.iecr.voting.entity.GatheringVoter;
import org.iecr.voting.exception.VoterAlreadyCheckedInException;
import org.iecr.voting.exception.VoterNotFoundException;
import org.iecr.voting.exception.InvalidGatheringStateException;
import org.iecr.voting.repository.GatheringRepository;
import org.iecr.voting.repository.GatheringVoterRepository;
import org.iecr.voting.service.VotingEventPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VoterServiceTest {

    @Mock
    private GatheringVoterRepository gatheringVoterRepository;

    @Mock
    private GatheringRepository gatheringRepository;

    @Mock
    private VotingEventPublisher votingEventPublisher;

    @InjectMocks
    private VoterService voterService;

    private GatheringVoter voterWithCheckedIn(LocalDateTime checkedInAt) {
        GatheringVoter v = new GatheringVoter();
        v.setToken("test-token");
        v.setBackupCode("TEST01");
        v.setFullName("Test Voter");
        v.setCheckedInAt(checkedInAt);
        return v;
    }

    @Test
    void checkIn_setsCheckedInAt() {
        GatheringVoter voter = voterWithCheckedIn(null);
        when(gatheringVoterRepository.findByToken("test-token")).thenReturn(Optional.of(voter));
        when(gatheringVoterRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        GatheringVoter result = voterService.checkIn("test-token");

        assertThat(result.getCheckedInAt()).isNotNull();
        verify(gatheringVoterRepository).save(voter);
    }

    @Test
    void checkIn_throwsWhenAlreadyCheckedIn() {
        GatheringVoter voter = voterWithCheckedIn(LocalDateTime.now());
        when(gatheringVoterRepository.findByToken("test-token")).thenReturn(Optional.of(voter));

        assertThatThrownBy(() -> voterService.checkIn("test-token"))
                .isInstanceOf(VoterAlreadyCheckedInException.class);
    }

    @Test
    void checkInByBackupCode_uppercasesInput() {
        GatheringVoter voter = voterWithCheckedIn(null);
        when(gatheringVoterRepository.findByBackupCode("ABCDEF")).thenReturn(Optional.of(voter));
        when(gatheringVoterRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        voterService.checkInByBackupCode("abcdef");

        verify(gatheringVoterRepository).findByBackupCode(eq("ABCDEF"));
    }

    @Test
    void markDeparted_setsDepartedAt() {
        GatheringVoter voter = voterWithCheckedIn(LocalDateTime.now()); // checked in, not departed
        when(gatheringVoterRepository.findById(1L)).thenReturn(Optional.of(voter));
        when(gatheringVoterRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        GatheringVoter result = voterService.markDeparted(1L);

        assertThat(result.getDepartedAt()).isNotNull();
    }

    @Test
    void markDeparted_throwsWhenNotPresent() {
        GatheringVoter voter = voterWithCheckedIn(null); // not checked in → not present
        when(gatheringVoterRepository.findById(1L)).thenReturn(Optional.of(voter));

        assertThatThrownBy(() -> voterService.markDeparted(1L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not currently present");
    }

    @Test
    void markReturned_clearsDepartedAt() {
        GatheringVoter voter = voterWithCheckedIn(LocalDateTime.now());
        voter.setDepartedAt(LocalDateTime.now());
        when(gatheringVoterRepository.findById(1L)).thenReturn(Optional.of(voter));
        when(gatheringVoterRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        GatheringVoter result = voterService.markReturned(1L);

        assertThat(result.getDepartedAt()).isNull();
    }

    @Test
    void markReturned_throwsWhenVoterNotFound() {
        when(gatheringVoterRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> voterService.markReturned(99L))
                .isInstanceOf(VoterNotFoundException.class);
    }

    @Test
    void getVoterByToken_returnsVoter() {
        GatheringVoter voter = voterWithCheckedIn(null);
        when(gatheringVoterRepository.findByToken("test-token")).thenReturn(Optional.of(voter));

        GatheringVoter result = voterService.getVoterByToken("test-token");

        assertThat(result).isEqualTo(voter);
    }

    @Test
    void getVoterByToken_throwsWhenNotFound() {
        when(gatheringVoterRepository.findByToken("bad-token")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> voterService.getVoterByToken("bad-token"))
                .isInstanceOf(VoterNotFoundException.class);
    }

    @Test
    void checkInByBackupCode_throwsWhenNotFound() {
        when(gatheringVoterRepository.findByBackupCode("NOCODE")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> voterService.checkInByBackupCode("nocode"))
                .isInstanceOf(VoterNotFoundException.class);
    }

    @Test
    void markDeparted_throwsWhenVoterNotFound() {
        when(gatheringVoterRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> voterService.markDeparted(99L))
                .isInstanceOf(VoterNotFoundException.class);
    }

    @Test
    void checkIn_alsoThrowsWhenAlreadyCheckedIn_viaBackupCode() {
        GatheringVoter voter = voterWithCheckedIn(LocalDateTime.now());
        when(gatheringVoterRepository.findByBackupCode("ABCDEF")).thenReturn(Optional.of(voter));

        assertThatThrownBy(() -> voterService.checkInByBackupCode("abcdef"))
                .isInstanceOf(VoterAlreadyCheckedInException.class);
    }
}

