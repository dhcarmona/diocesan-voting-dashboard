package org.iecr.voting.service;

import org.iecr.voting.dto.QuorumStatus;
import org.iecr.voting.entity.Gathering;
import org.iecr.voting.entity.GatheringVoter;
import org.iecr.voting.enums.GatheringEventType;
import org.iecr.voting.exception.VoterAlreadyCheckedInException;
import org.iecr.voting.exception.VoterNotFoundException;
import org.iecr.voting.repository.GatheringRepository;
import org.iecr.voting.repository.GatheringVoterRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@Transactional
public class VoterService {

    private final GatheringVoterRepository gatheringVoterRepository;
    private final GatheringRepository gatheringRepository;
    private final VotingEventPublisher eventPublisher;

    public VoterService(GatheringVoterRepository gatheringVoterRepository,
                        GatheringRepository gatheringRepository,
                        VotingEventPublisher eventPublisher) {
        this.gatheringVoterRepository = gatheringVoterRepository;
        this.gatheringRepository = gatheringRepository;
        this.eventPublisher = eventPublisher;
    }

    public GatheringVoter checkIn(String token) {
        GatheringVoter voter = gatheringVoterRepository.findByToken(token)
                .orElseThrow(() -> new VoterNotFoundException(token));
        if (voter.getCheckedInAt() != null) {
            throw new VoterAlreadyCheckedInException(voter.getId());
        }
        voter.setCheckedInAt(LocalDateTime.now());
        GatheringVoter saved = gatheringVoterRepository.save(voter);
        publishQuorumUpdate(saved, GatheringEventType.VOTER_CHECKED_IN);
        return saved;
    }

    public GatheringVoter checkInByBackupCode(String code) {
        String upper = code.toUpperCase();
        GatheringVoter voter = gatheringVoterRepository.findByBackupCode(upper)
                .orElseThrow(() -> new VoterNotFoundException(upper));
        if (voter.getCheckedInAt() != null) {
            throw new VoterAlreadyCheckedInException(voter.getId());
        }
        voter.setCheckedInAt(LocalDateTime.now());
        GatheringVoter saved = gatheringVoterRepository.save(voter);
        publishQuorumUpdate(saved, GatheringEventType.VOTER_CHECKED_IN);
        return saved;
    }

    public GatheringVoter markDeparted(Long voterId) {
        GatheringVoter voter = gatheringVoterRepository.findById(voterId)
                .orElseThrow(() -> new VoterNotFoundException(String.valueOf(voterId)));
        if (!voter.isPresent()) {
            throw new IllegalStateException("Voter is not currently present");
        }
        voter.setDepartedAt(LocalDateTime.now());
        GatheringVoter saved = gatheringVoterRepository.save(voter);
        publishQuorumUpdate(saved, GatheringEventType.VOTER_DEPARTED);
        return saved;
    }

    public GatheringVoter markReturned(Long voterId) {
        GatheringVoter voter = gatheringVoterRepository.findById(voterId)
                .orElseThrow(() -> new VoterNotFoundException(String.valueOf(voterId)));
        voter.setDepartedAt(null);
        GatheringVoter saved = gatheringVoterRepository.save(voter);
        publishQuorumUpdate(saved, GatheringEventType.VOTER_RETURNED);
        return saved;
    }

    public GatheringVoter getVoterByToken(String token) {
        return gatheringVoterRepository.findByToken(token)
                .orElseThrow(() -> new VoterNotFoundException(token));
    }

    private void publishQuorumUpdate(GatheringVoter voter, GatheringEventType type) {
        Gathering gathering = voter.getGathering();
        if (gathering == null) {
            return;
        }
        try {
            QuorumStatus quorumStatus = computeQuorumStatus(gathering);
            eventPublisher.publishQuorumUpdate(gathering.getId(), quorumStatus, type);
        } catch (Exception e) {
            // ignore publish errors
        }
    }

    private QuorumStatus computeQuorumStatus(Gathering gathering) {
        long registered = gatheringVoterRepository.countByGathering(gathering);
        long present = gatheringVoterRepository
                .countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(gathering);
        int pct = gathering.getAttendanceQuorumPct();
        long required = (long) Math.ceil(registered * pct / 100.0);
        return new QuorumStatus(registered, present, pct, present >= required);
    }
}
