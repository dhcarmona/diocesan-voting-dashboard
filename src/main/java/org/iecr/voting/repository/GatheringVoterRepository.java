package org.iecr.voting.repository;

import org.iecr.voting.entity.Gathering;
import org.iecr.voting.entity.GatheringVoter;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GatheringVoterRepository extends JpaRepository<GatheringVoter, Long> {

    Optional<GatheringVoter> findByToken(String token);

    Optional<GatheringVoter> findByBackupCode(String backupCode);

    List<GatheringVoter> findByGatheringOrderByFullNameAsc(Gathering gathering);

    long countByGathering(Gathering gathering);

    long countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(Gathering gathering);
}
