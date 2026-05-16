package org.iecr.voting.integration;

import org.iecr.voting.dto.VoterImportDto;
import org.iecr.voting.dto.VotingResult;
import org.iecr.voting.entity.*;
import org.iecr.voting.enums.ApprovalDenominator;
import org.iecr.voting.enums.VotingItemType;
import org.iecr.voting.exception.AlreadyVotedException;
import org.iecr.voting.repository.*;
import org.iecr.voting.service.GatheringService;
import org.iecr.voting.service.VoterService;
import org.iecr.voting.service.VotingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class VotingFlowIntegrationTest {

    @Autowired
    private GatheringService gatheringService;

    @Autowired
    private VoterService voterService;

    @Autowired
    private VotingService votingService;

    @Autowired
    private VoterParticipationRepository voterParticipationRepository;

    @Autowired
    private VoteRepository voteRepository;

    @Test
    void fullVotingFlow_resolutionPasses() {
        // 1. Create gathering (quorum 50%)
        Gathering gathering = gatheringService.createGathering(
                "Annual Assembly", LocalDate.now(), "Main Hall", 50);

        // 2. Import 4 voters
        List<GatheringVoter> voters = gatheringService.importVoters(gathering.getId(), List.of(
                new VoterImportDto("Alice", "555-0001"),
                new VoterImportDto("Bob", "555-0002"),
                new VoterImportDto("Carol", "555-0003"),
                new VoterImportDto("Dave", "555-0004")
        ));

        // 3. Advance to CHECK_IN
        gatheringService.advanceToCheckIn(gathering.getId());

        // 4. Check in 3 of 4 voters (75% → quorum met)
        voterService.checkIn(voters.get(0).getToken());
        voterService.checkIn(voters.get(1).getToken());
        voterService.checkIn(voters.get(2).getToken());

        // 5. Open session
        gatheringService.openSession(gathering.getId());

        // 6. Add a RESOLUTION voting item
        VotingItem resolutionItem = votingService.addVotingItem(
                gathering.getId(),
                VotingItemType.RESOLUTION,
                "Approve Annual Budget",
                "Do you approve the annual budget?",
                50,
                ApprovalDenominator.VOTES_CAST,
                false
        );

        VotingOption yesOption = votingService.addOption(resolutionItem.getId(), "Sí", true);
        VotingOption noOption = votingService.addOption(resolutionItem.getId(), "No", false);

        // 7. Open the voting item
        votingService.openVotingItem(resolutionItem.getId());

        // 8. Submit votes: 2 "Sí", 1 "No" via the 3 present voters
        votingService.submitVote(voters.get(0).getToken(), yesOption.getId());
        votingService.submitVote(voters.get(1).getToken(), yesOption.getId());
        votingService.submitVote(voters.get(2).getToken(), noOption.getId());

        // 9. Close the voting item
        votingService.closeVotingItem(resolutionItem.getId());

        // 10. Get results and assert
        VotingResult result = votingService.getResults(resolutionItem.getId());

        assertThat(result.totalVotesCast()).isEqualTo(3);
        assertThat(result.passed()).isTrue(); // 2/3 = 66.7% >= 50%
        assertThat(result.winnerOptionId()).isNull(); // RESOLUTION type has no winner
    }

    @Test
    void submitVote_preventsDoubleVote() {
        Gathering gathering = gatheringService.createGathering(
                "Double Vote Test", LocalDate.now(), "Room A", 50);

        GatheringVoter voter = gatheringService.addVoter(gathering.getId(), "Eve", "555-9999");

        gatheringService.advanceToCheckIn(gathering.getId());
        voterService.checkIn(voter.getToken());
        gatheringService.openSession(gathering.getId());

        VotingItem item = votingService.addVotingItem(
                gathering.getId(), VotingItemType.RESOLUTION, "Test", null, 50,
                ApprovalDenominator.VOTES_CAST, false);
        VotingOption opt = votingService.addOption(item.getId(), "Yes", true);
        votingService.openVotingItem(item.getId());

        // First vote succeeds
        votingService.submitVote(voter.getToken(), opt.getId());

        // Second vote must throw AlreadyVotedException
        assertThatThrownBy(() -> votingService.submitVote(voter.getToken(), opt.getId()))
                .isInstanceOf(AlreadyVotedException.class);
    }

    @Test
    void voteAnonymity_participationAndVoteAreUnlinked() {
        Gathering gathering = gatheringService.createGathering(
                "Anonymity Test", LocalDate.now(), "Room B", 50);

        GatheringVoter voter = gatheringService.addVoter(gathering.getId(), "Frank", "555-7777");

        gatheringService.advanceToCheckIn(gathering.getId());
        voterService.checkIn(voter.getToken());
        gatheringService.openSession(gathering.getId());

        VotingItem item = votingService.addVotingItem(
                gathering.getId(), VotingItemType.RESOLUTION, "Anonymity Resolution", null,
                50, ApprovalDenominator.VOTES_CAST, false);
        VotingOption opt = votingService.addOption(item.getId(), "Aye", true);
        votingService.openVotingItem(item.getId());

        votingService.submitVote(voter.getToken(), opt.getId());

        // Both tables have exactly one record
        assertThat(voterParticipationRepository.count()).isEqualTo(1);
        assertThat(voteRepository.count()).isEqualTo(1);

        // Vote has no voter reference at the type level
        List<Vote> votes = voteRepository.findAll();
        assertThat(votes).hasSize(1);
        Vote vote = votes.get(0);

        // Confirm Vote class has no field or method referencing GatheringVoter
        for (java.lang.reflect.Field field : Vote.class.getDeclaredFields()) {
            assertThat(field.getType()).isNotEqualTo(GatheringVoter.class);
        }
        for (java.lang.reflect.Method method : Vote.class.getDeclaredMethods()) {
            assertThat(method.getReturnType()).isNotEqualTo(GatheringVoter.class);
            for (Class<?> param : method.getParameterTypes()) {
                assertThat(param).isNotEqualTo(GatheringVoter.class);
            }
        }
    }
}
