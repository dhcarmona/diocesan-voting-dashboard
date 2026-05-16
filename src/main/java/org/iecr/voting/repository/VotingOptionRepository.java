package org.iecr.voting.repository;

import org.iecr.voting.entity.VotingItem;
import org.iecr.voting.entity.VotingOption;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VotingOptionRepository extends JpaRepository<VotingOption, Long> {

    List<VotingOption> findByVotingItemOrderBySequenceAsc(VotingItem votingItem);
}
