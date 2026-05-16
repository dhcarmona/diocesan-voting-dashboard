package org.iecr.voting.service;

import org.iecr.voting.entity.GatheringVoter;
import org.iecr.voting.exception.VoterAlreadyCheckedInException;
import org.iecr.voting.exception.VoterNotFoundException;
import org.iecr.voting.repository.GatheringVoterRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@Transactional
public class VoterService {

    private final GatheringVoterRepository gatheringVoterRepository;

    public VoterService(GatheringVoterRepository gatheringVoterRepository) {
        this.gatheringVoterRepository = gatheringVoterRepository;
    }

    public GatheringVoter checkIn(String token) {
        GatheringVoter voter = gatheringVoterRepository.findByToken(token)
                .orElseThrow(() -> new VoterNotFoundException(token));
        if (voter.getCheckedInAt() != null) {
            throw new VoterAlreadyCheckedInException(voter.getId());
        }
        voter.setCheckedInAt(LocalDateTime.now());
        return gatheringVoterRepository.save(voter);
    }

    public GatheringVoter checkInByBackupCode(String code) {
        String upper = code.toUpperCase();
        GatheringVoter voter = gatheringVoterRepository.findByBackupCode(upper)
                .orElseThrow(() -> new VoterNotFoundException(upper));
        if (voter.getCheckedInAt() != null) {
            throw new VoterAlreadyCheckedInException(voter.getId());
        }
        voter.setCheckedInAt(LocalDateTime.now());
        return gatheringVoterRepository.save(voter);
    }

    public GatheringVoter markDeparted(Long voterId) {
        GatheringVoter voter = gatheringVoterRepository.findById(voterId)
                .orElseThrow(() -> new VoterNotFoundException(String.valueOf(voterId)));
        if (!voter.isPresent()) {
            throw new IllegalStateException("Voter is not currently present");
        }
        voter.setDepartedAt(LocalDateTime.now());
        return gatheringVoterRepository.save(voter);
    }

    public GatheringVoter markReturned(Long voterId) {
        GatheringVoter voter = gatheringVoterRepository.findById(voterId)
                .orElseThrow(() -> new VoterNotFoundException(String.valueOf(voterId)));
        voter.setDepartedAt(null);
        return gatheringVoterRepository.save(voter);
    }

    public GatheringVoter getVoterByToken(String token) {
        return gatheringVoterRepository.findByToken(token)
                .orElseThrow(() -> new VoterNotFoundException(token));
    }
}
