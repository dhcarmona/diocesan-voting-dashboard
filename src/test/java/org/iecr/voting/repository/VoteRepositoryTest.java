package org.iecr.voting.repository;

import org.iecr.voting.entity.*;
import org.iecr.voting.enums.GatheringStatus;
import org.iecr.voting.enums.VotingItemStatus;
import org.iecr.voting.enums.VotingItemType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class VoteRepositoryTest {

    @Autowired
    private GatheringRepository gatheringRepository;

    @Autowired
    private VotingItemRepository votingItemRepository;

    @Autowired
    private VotingOptionRepository votingOptionRepository;

    @Autowired
    private VoteRepository voteRepository;

    private VotingItem item;
    private VotingOption optionA;
    private VotingOption optionB;

    @BeforeEach
    void setUp() {
        Gathering g = new Gathering();
        g.setName("Test");
        g.setDate(LocalDate.now());
        g.setAttendanceQuorumPct(50);
        g.setStatus(GatheringStatus.SETUP);
        gatheringRepository.save(g);

        item = new VotingItem();
        item.setGathering(g);
        item.setTitle("Vote Test");
        item.setType(VotingItemType.POSITION);
        item.setStatus(VotingItemStatus.OPEN);
        item.setSequence(1);
        votingItemRepository.save(item);

        optionA = new VotingOption();
        optionA.setVotingItem(item);
        optionA.setLabel("Option A");
        optionA.setSequence(1);
        votingOptionRepository.save(optionA);

        optionB = new VotingOption();
        optionB.setVotingItem(item);
        optionB.setLabel("Option B");
        optionB.setSequence(2);
        votingOptionRepository.save(optionB);

        // 3 votes for A
        saveVote(optionA);
        saveVote(optionA);
        saveVote(optionA);
        // 2 votes for B
        saveVote(optionB);
        saveVote(optionB);
    }

    private void saveVote(VotingOption option) {
        Vote v = new Vote();
        v.setVotingItem(item);
        v.setVotingOption(option);
        v.setSubmittedAt(LocalDateTime.now());
        voteRepository.save(v);
    }

    @Test
    void countByVotingOption_returnsCorrectCount() {
        assertThat(voteRepository.countByVotingOption(optionA)).isEqualTo(3);
        assertThat(voteRepository.countByVotingOption(optionB)).isEqualTo(2);
    }

    @Test
    void countByVotingItem_returnsTotalVotes() {
        assertThat(voteRepository.countByVotingItem(item)).isEqualTo(5);
    }
}
