package org.iecr.voting.repository;

import org.iecr.voting.entity.GatheringVoter;
import org.iecr.voting.entity.VoterParticipation;
import org.iecr.voting.entity.VotingItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VoterParticipationRepository extends JpaRepository<VoterParticipation, Long> {

    boolean existsByGatheringVoterAndVotingItem(GatheringVoter voter, VotingItem item);

    long countByVotingItem(VotingItem item);

    void deleteByVotingItem(VotingItem item);
}
