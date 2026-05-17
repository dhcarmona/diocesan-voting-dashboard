package org.iecr.voting.service;

import org.iecr.voting.dto.QuorumStatus;
import org.iecr.voting.dto.VoterImportDto;
import org.iecr.voting.entity.Gathering;
import org.iecr.voting.entity.GatheringVoter;
import org.iecr.voting.enums.GatheringStatus;
import org.iecr.voting.enums.VotingItemStatus;
import org.iecr.voting.exception.GatheringNotFoundException;
import org.iecr.voting.exception.InvalidGatheringStateException;
import org.springframework.web.server.ResponseStatusException;
import org.iecr.voting.exception.QuorumNotMetException;
import org.iecr.voting.repository.GatheringRepository;
import org.iecr.voting.repository.GatheringVoterRepository;
import org.iecr.voting.repository.VotingItemRepository;
import org.iecr.voting.service.VotingEventPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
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

    @Mock
    private VotingEventPublisher votingEventPublisher;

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

    @Test
    void addVoter_savesVoterWithGeneratedToken() {
        Gathering g = gatheringWithStatus(GatheringStatus.SETUP);
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));
        when(tokenService.generateToken()).thenReturn("tok-abc");
        when(tokenService.generateBackupCode()).thenReturn("BACK01");
        when(gatheringVoterRepository.findByToken("tok-abc")).thenReturn(Optional.empty());
        when(gatheringVoterRepository.findByBackupCode("BACK01")).thenReturn(Optional.empty());
        when(gatheringVoterRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        GatheringVoter result = gatheringService.addVoter(1L, "Alice", "555-0001");

        assertThat(result.getToken()).isEqualTo("tok-abc");
        assertThat(result.getBackupCode()).isEqualTo("BACK01");
        verify(gatheringVoterRepository).save(any(GatheringVoter.class));
    }

    @Test
    void addVoter_throwsWhenGatheringInSession() {
        Gathering g = gatheringWithStatus(GatheringStatus.IN_SESSION);
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));

        assertThatThrownBy(() -> gatheringService.addVoter(1L, "Alice", "555-0001"))
                .isInstanceOf(InvalidGatheringStateException.class);
    }

    @Test
    void importVoters_addsOneVoterPerDto() {
        Gathering g = gatheringWithStatus(GatheringStatus.SETUP);
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));
        when(tokenService.generateToken()).thenReturn("tok1", "tok2", "tok3");
        when(tokenService.generateBackupCode()).thenReturn("BC1", "BC2", "BC3");
        when(gatheringVoterRepository.findByToken(any())).thenReturn(Optional.empty());
        when(gatheringVoterRepository.findByBackupCode(any())).thenReturn(Optional.empty());
        when(gatheringVoterRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        List<GatheringVoter> result = gatheringService.importVoters(1L, List.of(
                new VoterImportDto("Alice", "111"),
                new VoterImportDto("Bob", "222"),
                new VoterImportDto("Carol", "333")
        ));

        assertThat(result).hasSize(3);
        verify(gatheringVoterRepository, times(3)).save(any(GatheringVoter.class));
    }

    @Test
    void getQuorumStatus_returnsCorrectData() {
        Gathering g = gatheringWithStatus(GatheringStatus.IN_SESSION);
        // helper already sets attendanceQuorumPct=60
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));
        when(gatheringVoterRepository.countByGathering(g)).thenReturn(100L);
        when(gatheringVoterRepository.countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(g))
                .thenReturn(70L);

        QuorumStatus status = gatheringService.getQuorumStatus(1L);

        assertThat(status.registered()).isEqualTo(100L);
        assertThat(status.present()).isEqualTo(70L);
        assertThat(status.quorumPct()).isEqualTo(60);
        assertThat(status.quorumReached()).isTrue(); // 70 >= ceil(100 * 0.60) = 60
    }

    @Test
    void closeGathering_succeedsWithNoOpenItems() {
        Gathering g = gatheringWithStatus(GatheringStatus.IN_SESSION);
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));
        when(votingItemRepository.existsByGatheringAndStatus(g, VotingItemStatus.OPEN)).thenReturn(false);
        when(gatheringRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        gatheringService.closeGathering(1L);

        assertThat(g.getStatus()).isEqualTo(GatheringStatus.CLOSED);
    }

    @Test
    void listGatherings_returnsAll() {
        Gathering g1 = gatheringWithStatus(GatheringStatus.SETUP);
        Gathering g2 = gatheringWithStatus(GatheringStatus.IN_SESSION);
        when(gatheringRepository.findAllByOrderByDateDesc()).thenReturn(List.of(g1, g2));

        List<Gathering> result = gatheringService.listGatherings();

        assertThat(result).hasSize(2).containsExactly(g1, g2);
    }

    @Test
    void advanceToCheckIn_succeedsFromSetup() {
        Gathering g = gatheringWithStatus(GatheringStatus.SETUP);
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));
        when(gatheringRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        gatheringService.advanceToCheckIn(1L);

        assertThat(g.getStatus()).isEqualTo(GatheringStatus.CHECK_IN);
    }

    @Test
    void openSession_throwsWhenNotInCheckIn() {
        Gathering g = gatheringWithStatus(GatheringStatus.SETUP);
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));

        assertThatThrownBy(() -> gatheringService.openSession(1L))
                .isInstanceOf(InvalidGatheringStateException.class);
    }

    @Test
    void getVoters_returnsListOrderedByName() {
        Gathering g = gatheringWithStatus(GatheringStatus.IN_SESSION);
        GatheringVoter v1 = new GatheringVoter();
        v1.setFullName("Alice");
        GatheringVoter v2 = new GatheringVoter();
        v2.setFullName("Bob");
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));
        when(gatheringVoterRepository.findByGatheringOrderByFullNameAsc(g)).thenReturn(List.of(v1, v2));

        List<GatheringVoter> result = gatheringService.getVoters(1L);

        assertThat(result).containsExactly(v1, v2);
    }

    @Test
    void removeVoter_success() {
        Gathering g = gatheringWithStatus(GatheringStatus.SETUP);
        GatheringVoter voter = new GatheringVoter();
        voter.setGathering(g);
        try {
            var f = Gathering.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(g, 1L);
            var fv = GatheringVoter.class.getDeclaredField("id");
            fv.setAccessible(true);
            fv.set(voter, 10L);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));
        when(gatheringVoterRepository.findById(10L)).thenReturn(Optional.of(voter));

        gatheringService.removeVoter(1L, 10L);

        verify(gatheringVoterRepository).delete(voter);
    }

    @Test
    void removeVoter_throwsWhenGatheringNotSetup() {
        Gathering g = gatheringWithStatus(GatheringStatus.IN_SESSION);
        try {
            var f = Gathering.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(g, 1L);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));

        assertThatThrownBy(() -> gatheringService.removeVoter(1L, 10L))
                .isInstanceOf(InvalidGatheringStateException.class);
    }

    @Test
    void removeVoter_throwsWhenVoterNotFound() {
        Gathering g = gatheringWithStatus(GatheringStatus.SETUP);
        try {
            var f = Gathering.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(g, 1L);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g));
        when(gatheringVoterRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> gatheringService.removeVoter(1L, 99L))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void removeVoter_throwsWhenVoterBelongsToDifferentGathering() {
        Gathering g1 = gatheringWithStatus(GatheringStatus.SETUP);
        Gathering g2 = gatheringWithStatus(GatheringStatus.SETUP);
        GatheringVoter voter = new GatheringVoter();
        voter.setGathering(g2);
        try {
            var f = Gathering.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(g1, 1L);
            f.set(g2, 2L);
            var fv = GatheringVoter.class.getDeclaredField("id");
            fv.setAccessible(true);
            fv.set(voter, 10L);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        when(gatheringRepository.findById(1L)).thenReturn(Optional.of(g1));
        when(gatheringVoterRepository.findById(10L)).thenReturn(Optional.of(voter));

        assertThatThrownBy(() -> gatheringService.removeVoter(1L, 10L))
                .isInstanceOf(ResponseStatusException.class);
    }
}
