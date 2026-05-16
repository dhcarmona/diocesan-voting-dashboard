package org.iecr.voting.repository;

import org.iecr.voting.entity.Gathering;
import org.iecr.voting.enums.GatheringStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GatheringRepository extends JpaRepository<Gathering, Long> {

    List<Gathering> findAllByOrderByDateDesc();

    List<Gathering> findByStatusOrderByDateDesc(GatheringStatus status);
}
