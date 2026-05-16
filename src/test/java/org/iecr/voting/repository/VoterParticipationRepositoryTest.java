package org.iecr.voting.repository;

import org.iecr.voting.entity.*;
import org.iecr.voting.enums.GatheringStatus;
import org.iecr.voting.enums.VotingItemStatus;
import org.iecr.voting.enums.VotingItemType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class VoterParticipationRepositoryTest {

    @Autowired
    private GatheringRepository gatheringRepository;

    @Autowired
    private GatheringVoterRepository gatheringVoterRepository;

    @Autowired
    private VotingItemRepository votingItemRepository;

    @Autowired
    private VoterParticipationRepository voterParticipationRepository;

    private Gathering savedGathering() {
        Gathering g = new Gathering();
        g.setName("Test");
        g.setDate(LocalDate.now());
        g.setAttendanceQuorumPct(50);
        g.setStatus(GatheringStatus.SETUP);
        return gatheringRepository.save(g);
    }

    private GatheringVoter savedVoter(Gathering g, String token, String code) {
        GatheringVoter v = new GatheringVoter();
        v.setGathering(g);
        v.setFullName("Voter");
        v.setToken(token);
        v.setBackupCode(code);
        return gatheringVoterRepository.save(v);
    }

    private VotingItem savedItem(Gathering g) {
        VotingItem item = new VotingItem();
        item.setGathering(g);
        item.setTitle("Test Item");
        item.setType(VotingItemType.RESOLUTION);
        item.setStatus(VotingItemStatus.OPEN);
        item.setSequence(1);
        return votingItemRepository.save(item);
    }

    private VoterParticipation savedParticipation(GatheringVoter voter, VotingItem item) {
        VoterParticipation p = new VoterParticipation();
        p.setGatheringVoter(voter);
        p.setVotingItem(item);
        p.setVotedAt(LocalDateTime.now());
        return voterParticipationRepository.save(p);
    }

    @Test
    void existsByGatheringVoterAndVotingItem_returnsTrueWhenExists() {
        Gathering g = savedGathering();
        GatheringVoter voter = savedVoter(g, "tok1", "BC1");
        VotingItem item = savedItem(g);
        savedParticipation(voter, item);

        assertThat(voterParticipationRepository.existsByGatheringVoterAndVotingItem(voter, item)).isTrue();
    }

    @Test
    void existsByGatheringVoterAndVotingItem_returnsFalseWhenMissing() {
        Gathering g = savedGathering();
        GatheringVoter voter = savedVoter(g, "tok2", "BC2");
        VotingItem item = savedItem(g);

        assertThat(voterParticipationRepository.existsByGatheringVoterAndVotingItem(voter, item)).isFalse();
    }

    @Test
    void uniqueConstraint_preventsDoubleVote() {
        Gathering g = savedGathering();
        GatheringVoter voter = savedVoter(g, "tok3", "BC3");
        VotingItem item = savedItem(g);
        savedParticipation(voter, item);

        VoterParticipation duplicate = new VoterParticipation();
        duplicate.setGatheringVoter(voter);
        duplicate.setVotingItem(item);
        duplicate.setVotedAt(LocalDateTime.now());

        assertThatThrownBy(() -> {
            voterParticipationRepository.save(duplicate);
            voterParticipationRepository.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }
}
