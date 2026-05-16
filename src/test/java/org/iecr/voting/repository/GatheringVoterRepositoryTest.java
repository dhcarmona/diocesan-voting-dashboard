package org.iecr.voting.repository;

import org.iecr.voting.entity.Gathering;
import org.iecr.voting.entity.GatheringVoter;
import org.iecr.voting.enums.GatheringStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class GatheringVoterRepositoryTest {

    @Autowired
    private GatheringVoterRepository gatheringVoterRepository;

    @Autowired
    private GatheringRepository gatheringRepository;

    private Gathering savedGathering() {
        Gathering g = new Gathering();
        g.setName("Test Gathering");
        g.setDate(LocalDate.now());
        g.setAttendanceQuorumPct(50);
        g.setStatus(GatheringStatus.SETUP);
        return gatheringRepository.save(g);
    }

    private GatheringVoter buildVoter(Gathering gathering, String token, String backupCode) {
        GatheringVoter v = new GatheringVoter();
        v.setGathering(gathering);
        v.setFullName("Test Voter");
        v.setToken(token);
        v.setBackupCode(backupCode);
        return v;
    }

    @Test
    void findByToken_returnsVoter() {
        Gathering g = savedGathering();
        gatheringVoterRepository.save(buildVoter(g, "abc123token", "CODE1"));

        Optional<GatheringVoter> result = gatheringVoterRepository.findByToken("abc123token");

        assertThat(result).isPresent();
        assertThat(result.get().getToken()).isEqualTo("abc123token");
    }

    @Test
    void findByToken_returnsEmpty_whenNotFound() {
        Optional<GatheringVoter> result = gatheringVoterRepository.findByToken("nonexistent");
        assertThat(result).isEmpty();
    }

    @Test
    void findByBackupCode_returnsVoter() {
        Gathering g = savedGathering();
        gatheringVoterRepository.save(buildVoter(g, "tokenXYZ", "BACKUP1"));

        Optional<GatheringVoter> result = gatheringVoterRepository.findByBackupCode("BACKUP1");

        assertThat(result).isPresent();
        assertThat(result.get().getBackupCode()).isEqualTo("BACKUP1");
    }

    @Test
    void countPresent_countsOnlyCheckedInAndNotDeparted() {
        Gathering g = savedGathering();

        // Voter 1: not checked in
        GatheringVoter v1 = buildVoter(g, "tok1", "BC1");
        gatheringVoterRepository.save(v1);

        // Voter 2: checked in (present)
        GatheringVoter v2 = buildVoter(g, "tok2", "BC2");
        v2.setCheckedInAt(LocalDateTime.now());
        gatheringVoterRepository.save(v2);

        // Voter 3: checked in and departed
        GatheringVoter v3 = buildVoter(g, "tok3", "BC3");
        v3.setCheckedInAt(LocalDateTime.now());
        v3.setDepartedAt(LocalDateTime.now());
        gatheringVoterRepository.save(v3);

        // Voter 4: checked in and returned (departedAt cleared → present)
        GatheringVoter v4 = buildVoter(g, "tok4", "BC4");
        v4.setCheckedInAt(LocalDateTime.now());
        gatheringVoterRepository.save(v4);

        long count = gatheringVoterRepository
                .countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(g);

        assertThat(count).isEqualTo(2);
    }
}
