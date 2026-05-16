package org.iecr.voting.repository;

import org.iecr.voting.entity.Gathering;
import org.iecr.voting.entity.VotingItem;
import org.iecr.voting.enums.VotingItemStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VotingItemRepository extends JpaRepository<VotingItem, Long> {

    List<VotingItem> findByGatheringOrderBySequenceAsc(Gathering gathering);

    Optional<VotingItem> findByGatheringAndStatus(Gathering gathering, VotingItemStatus status);

    Optional<VotingItem> findTopByGatheringAndStatusOrderBySequenceDesc(Gathering gathering, VotingItemStatus status);

    boolean existsByGatheringAndStatus(Gathering gathering, VotingItemStatus status);
}
