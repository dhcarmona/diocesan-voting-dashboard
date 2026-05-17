package org.iecr.voting.repository;

import org.iecr.voting.entity.Vote;
import org.iecr.voting.entity.VotingItem;
import org.iecr.voting.entity.VotingOption;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VoteRepository extends JpaRepository<Vote, Long> {

    long countByVotingOption(VotingOption option);

    long countByVotingItem(VotingItem item);

    java.util.List<Vote> findByVotingItem(VotingItem item);

    void deleteByVotingItem(VotingItem item);
}
