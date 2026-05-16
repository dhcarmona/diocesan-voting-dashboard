package org.iecr.voting.service;

import org.iecr.voting.dto.QuorumStatus;
import org.iecr.voting.dto.VoterImportDto;
import org.iecr.voting.entity.Gathering;
import org.iecr.voting.entity.GatheringVoter;
import org.iecr.voting.enums.GatheringStatus;
import org.iecr.voting.enums.VotingItemStatus;
import org.iecr.voting.exception.GatheringNotFoundException;
import org.iecr.voting.exception.InvalidGatheringStateException;
import org.iecr.voting.exception.QuorumNotMetException;
import org.iecr.voting.repository.GatheringRepository;
import org.iecr.voting.repository.GatheringVoterRepository;
import org.iecr.voting.repository.VotingItemRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class GatheringService {

    private final GatheringRepository gatheringRepository;
    private final GatheringVoterRepository gatheringVoterRepository;
    private final VotingItemRepository votingItemRepository;
    private final TokenService tokenService;
    private final VotingEventPublisher eventPublisher;

    public GatheringService(GatheringRepository gatheringRepository,
                            GatheringVoterRepository gatheringVoterRepository,
                            VotingItemRepository votingItemRepository,
                            TokenService tokenService,
                            VotingEventPublisher eventPublisher) {
        this.gatheringRepository = gatheringRepository;
        this.gatheringVoterRepository = gatheringVoterRepository;
        this.votingItemRepository = votingItemRepository;
        this.tokenService = tokenService;
        this.eventPublisher = eventPublisher;
    }

    public Gathering createGathering(String name, LocalDate date, String location, int attendanceQuorumPct) {
        Gathering gathering = new Gathering();
        gathering.setName(name);
        gathering.setDate(date);
        gathering.setLocation(location);
        gathering.setAttendanceQuorumPct(attendanceQuorumPct);
        gathering.setStatus(GatheringStatus.SETUP);
        return gatheringRepository.save(gathering);
    }

    public Gathering getGathering(Long id) {
        return gatheringRepository.findById(id)
                .orElseThrow(() -> new GatheringNotFoundException(id));
    }

    public List<Gathering> listGatherings() {
        return gatheringRepository.findAllByOrderByDateDesc();
    }

    public GatheringVoter addVoter(Long gatheringId, String fullName, String phoneNumber) {
        Gathering gathering = getGathering(gatheringId);
        if (gathering.getStatus() != GatheringStatus.SETUP && gathering.getStatus() != GatheringStatus.CHECK_IN) {
            throw new InvalidGatheringStateException(
                    "Cannot add voters to a gathering in status: " + gathering.getStatus());
        }

        String token = generateUniqueToken();
        String backupCode = generateUniqueBackupCode();

        GatheringVoter voter = new GatheringVoter();
        voter.setGathering(gathering);
        voter.setFullName(fullName);
        voter.setPhoneNumber(phoneNumber);
        voter.setToken(token);
        voter.setBackupCode(backupCode);

        return gatheringVoterRepository.save(voter);
    }

    public void removeVoter(Long gatheringId, Long voterId) {
        Gathering gathering = getGathering(gatheringId);
        if (gathering.getStatus() != GatheringStatus.SETUP) {
            throw new InvalidGatheringStateException(
                    "Cannot remove voters from a gathering in status: " + gathering.getStatus());
        }
        GatheringVoter voter = gatheringVoterRepository.findById(voterId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Voter not found"));
        if (!voter.getGathering().getId().equals(gatheringId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Voter not found in this gathering");
        }
        gatheringVoterRepository.delete(voter);
    }

    public List<GatheringVoter> importVoters(Long gatheringId, List<VoterImportDto> voters) {
        List<GatheringVoter> created = new ArrayList<>();
        for (VoterImportDto dto : voters) {
            created.add(addVoter(gatheringId, dto.fullName(), dto.phoneNumber()));
        }
        return created;
    }

    public List<GatheringVoter> getVoters(Long gatheringId) {
        Gathering gathering = getGathering(gatheringId);
        return gatheringVoterRepository.findByGatheringOrderByFullNameAsc(gathering);
    }

    public QuorumStatus getQuorumStatus(Long gatheringId) {
        Gathering gathering = getGathering(gatheringId);
        long registered = gatheringVoterRepository.countByGathering(gathering);
        long present = gatheringVoterRepository
                .countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(gathering);
        int quorumPct = gathering.getAttendanceQuorumPct();
        long required = (long) Math.ceil(registered * quorumPct / 100.0);
        boolean met = present >= required;
        return new QuorumStatus(registered, present, quorumPct, met);
    }

    public void advanceToCheckIn(Long gatheringId) {
        Gathering gathering = getGathering(gatheringId);
        if (gathering.getStatus() != GatheringStatus.SETUP) {
            throw new InvalidGatheringStateException(
                    "Gathering must be in SETUP to advance to CHECK_IN, but is: " + gathering.getStatus());
        }
        gathering.setStatus(GatheringStatus.CHECK_IN);
        gatheringRepository.save(gathering);
    }

    public void openSession(Long gatheringId) {
        Gathering gathering = getGathering(gatheringId);
        if (gathering.getStatus() != GatheringStatus.CHECK_IN) {
            throw new InvalidGatheringStateException(
                    "Gathering must be in CHECK_IN to open session, but is: " + gathering.getStatus());
        }
        long registered = gatheringVoterRepository.countByGathering(gathering);
        long present = gatheringVoterRepository
                .countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(gathering);
        long required = (long) Math.ceil(registered * gathering.getAttendanceQuorumPct() / 100.0);
        if (present < required) {
            throw new QuorumNotMetException(present, required);
        }
        gathering.setStatus(GatheringStatus.IN_SESSION);
        gatheringRepository.save(gathering);
        eventPublisher.publishSessionOpened(gatheringId);
    }

    public void closeGathering(Long gatheringId) {
        Gathering gathering = getGathering(gatheringId);
        if (gathering.getStatus() != GatheringStatus.IN_SESSION) {
            throw new InvalidGatheringStateException(
                    "Gathering must be IN_SESSION to close, but is: " + gathering.getStatus());
        }
        if (votingItemRepository.existsByGatheringAndStatus(gathering, VotingItemStatus.OPEN)) {
            throw new InvalidGatheringStateException(
                    "Cannot close gathering while a voting item is still open");
        }
        gathering.setStatus(GatheringStatus.CLOSED);
        gatheringRepository.save(gathering);
        eventPublisher.publishSessionClosed(gatheringId);
    }

    // --- private helpers ---

    private String generateUniqueToken() {
        for (int attempt = 0; attempt < 10; attempt++) {
            String candidate = tokenService.generateToken();
            if (gatheringVoterRepository.findByToken(candidate).isEmpty()) {
                return candidate;
            }
        }
        throw new IllegalStateException("Failed to generate a unique token after 10 attempts");
    }

    private String generateUniqueBackupCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            String candidate = tokenService.generateBackupCode();
            if (gatheringVoterRepository.findByBackupCode(candidate).isEmpty()) {
                return candidate;
            }
        }
        throw new IllegalStateException("Failed to generate a unique backup code after 10 attempts");
    }
}
