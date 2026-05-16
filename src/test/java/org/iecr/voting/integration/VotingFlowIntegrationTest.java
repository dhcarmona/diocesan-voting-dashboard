package org.iecr.voting.integration;

import org.iecr.voting.dto.VoterImportDto;
import org.iecr.voting.dto.VotingResult;
import org.iecr.voting.entity.*;
import org.iecr.voting.enums.ApprovalDenominator;
import org.iecr.voting.enums.GatheringStatus;
import org.iecr.voting.enums.VotingItemType;
import org.iecr.voting.exception.AlreadyVotedException;
import org.iecr.voting.exception.QuorumNotMetException;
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

    @Test
    void fullVotingFlow_positionVote_winnerDeclared() {
        // Create gathering with 50% quorum
        Gathering gathering = gatheringService.createGathering(
                "Position Vote Test", LocalDate.now(), "Hall A", 50);

        // Import 5 voters
        List<GatheringVoter> voters = gatheringService.importVoters(gathering.getId(), List.of(
                new VoterImportDto("Voter 1", "555-0001"),
                new VoterImportDto("Voter 2", "555-0002"),
                new VoterImportDto("Voter 3", "555-0003"),
                new VoterImportDto("Voter 4", "555-0004"),
                new VoterImportDto("Voter 5", "555-0005")
        ));

        // Check in all 5
        gatheringService.advanceToCheckIn(gathering.getId());
        for (GatheringVoter v : voters) {
            voterService.checkIn(v.getToken());
        }

        // Open session
        gatheringService.openSession(gathering.getId());

        // Add POSITION item
        VotingItem positionItem = votingService.addVotingItem(
                gathering.getId(), VotingItemType.POSITION, "Elect Secretary",
                null, null, null, false);

        // Add 3 candidates
        VotingOption alice = votingService.addOption(positionItem.getId(), "Alice Smith", false);
        VotingOption bob   = votingService.addOption(positionItem.getId(), "Bob Jones", false);
        VotingOption carol = votingService.addOption(positionItem.getId(), "Carol Díaz", false);

        // Open voting
        votingService.openVotingItem(positionItem.getId());

        // 3 votes for Alice, 1 for Bob, 1 for Carol
        votingService.submitVote(voters.get(0).getToken(), alice.getId());
        votingService.submitVote(voters.get(1).getToken(), alice.getId());
        votingService.submitVote(voters.get(2).getToken(), alice.getId());
        votingService.submitVote(voters.get(3).getToken(), bob.getId());
        votingService.submitVote(voters.get(4).getToken(), carol.getId());

        // Close
        votingService.closeVotingItem(positionItem.getId());

        // Assert results
        VotingResult result = votingService.getResults(positionItem.getId());
        assertThat(result.hasTie()).isFalse();
        assertThat(result.winnerOptionId()).isEqualTo(alice.getId());
        assertThat(result.passed()).isNull(); // POSITION has no passed
        assertThat(result.totalVotesCast()).isEqualTo(5);
    }

    @Test
    void fullVotingFlow_positionVote_tieDetected() {
        Gathering gathering = gatheringService.createGathering(
                "Tie Test", LocalDate.now(), "Hall B", 50);

        List<GatheringVoter> voters = gatheringService.importVoters(gathering.getId(), List.of(
                new VoterImportDto("Voter A", "555-1001"),
                new VoterImportDto("Voter B", "555-1002"),
                new VoterImportDto("Voter C", "555-1003"),
                new VoterImportDto("Voter D", "555-1004")
        ));

        gatheringService.advanceToCheckIn(gathering.getId());
        for (GatheringVoter v : voters) {
            voterService.checkIn(v.getToken());
        }
        gatheringService.openSession(gathering.getId());

        VotingItem positionItem = votingService.addVotingItem(
                gathering.getId(), VotingItemType.POSITION, "Elect President",
                null, null, null, false);

        VotingOption candidate1 = votingService.addOption(positionItem.getId(), "Candidate One", false);
        VotingOption candidate2 = votingService.addOption(positionItem.getId(), "Candidate Two", false);

        votingService.openVotingItem(positionItem.getId());

        // 2 votes each → tie
        votingService.submitVote(voters.get(0).getToken(), candidate1.getId());
        votingService.submitVote(voters.get(1).getToken(), candidate1.getId());
        votingService.submitVote(voters.get(2).getToken(), candidate2.getId());
        votingService.submitVote(voters.get(3).getToken(), candidate2.getId());

        votingService.closeVotingItem(positionItem.getId());

        VotingResult result = votingService.getResults(positionItem.getId());
        assertThat(result.hasTie()).isTrue();
        assertThat(result.winnerOptionId()).isNull();
    }

    @Test
    void quorumDrop_preventsOpeningNextItem() {
        // 60% quorum on 5 voters → requires ceil(5 * 0.6) = 3
        Gathering gathering = gatheringService.createGathering(
                "Quorum Drop Test", LocalDate.now(), "Hall C", 60);

        List<GatheringVoter> voters = gatheringService.importVoters(gathering.getId(), List.of(
                new VoterImportDto("V1", "555-2001"),
                new VoterImportDto("V2", "555-2002"),
                new VoterImportDto("V3", "555-2003"),
                new VoterImportDto("V4", "555-2004"),
                new VoterImportDto("V5", "555-2005")
        ));

        gatheringService.advanceToCheckIn(gathering.getId());

        // Check in exactly 3 (meets quorum)
        voterService.checkIn(voters.get(0).getToken());
        voterService.checkIn(voters.get(1).getToken());
        voterService.checkIn(voters.get(2).getToken());

        gatheringService.openSession(gathering.getId());

        // One voter departs → only 2 present → quorum broken
        voterService.markDeparted(voters.get(0).getId());

        // Add a voting item (no quorum check here)
        VotingItem item = votingService.addVotingItem(
                gathering.getId(), VotingItemType.RESOLUTION, "Emergency Resolution",
                null, 50, ApprovalDenominator.VOTES_CAST, false);
        votingService.addOption(item.getId(), "Sí", true);
        votingService.addOption(item.getId(), "No", false);

        // Attempt to open → should fail with QuorumNotMetException
        assertThatThrownBy(() -> votingService.openVotingItem(item.getId()))
                .isInstanceOf(QuorumNotMetException.class);
    }

    @Test
    void backupCodeCheckIn_works() {
        Gathering gathering = gatheringService.createGathering(
                "Backup Code Test", LocalDate.now(), "Room Z", 50);

        GatheringVoter voter = gatheringService.addVoter(gathering.getId(), "Grace", "555-3001");
        String backupCode = voter.getBackupCode();

        gatheringService.advanceToCheckIn(gathering.getId());

        GatheringVoter checkedIn = voterService.checkInByBackupCode(backupCode);

        assertThat(checkedIn.getCheckedInAt()).isNotNull();
    }

    @Test
    void resolutionWithMembersPresentDenominator_fullFlow() {
        // 4 voters, 50% quorum
        Gathering gathering = gatheringService.createGathering(
                "Members Present Test", LocalDate.now(), "Hall D", 50);

        List<GatheringVoter> voters = gatheringService.importVoters(gathering.getId(), List.of(
                new VoterImportDto("M1", "555-4001"),
                new VoterImportDto("M2", "555-4002"),
                new VoterImportDto("M3", "555-4003"),
                new VoterImportDto("M4", "555-4004")
        ));

        gatheringService.advanceToCheckIn(gathering.getId());
        for (GatheringVoter v : voters) {
            voterService.checkIn(v.getToken());
        }
        gatheringService.openSession(gathering.getId());

        // RESOLUTION with 75% threshold over MEMBERS_PRESENT
        VotingItem resolution = votingService.addVotingItem(
                gathering.getId(), VotingItemType.RESOLUTION, "Special Resolution",
                null, 75, ApprovalDenominator.MEMBERS_PRESENT, false);

        VotingOption si = votingService.addOption(resolution.getId(), "Sí", true);
        VotingOption no = votingService.addOption(resolution.getId(), "No", false);

        votingService.openVotingItem(resolution.getId());

        // 3 of 4 present vote "Sí" = 75% exactly → should PASS
        votingService.submitVote(voters.get(0).getToken(), si.getId());
        votingService.submitVote(voters.get(1).getToken(), si.getId());
        votingService.submitVote(voters.get(2).getToken(), si.getId());

        votingService.closeVotingItem(resolution.getId());

        VotingResult result = votingService.getResults(resolution.getId());
        assertThat(result.passed()).isTrue(); // 3/4 = 75.0 >= 75
    }

    @Test
    void closeGathering_succeeds() {
        Gathering gathering = gatheringService.createGathering(
                "Close Test", LocalDate.now(), "Room A", 50);

        GatheringVoter voter = gatheringService.addVoter(gathering.getId(), "Henry", "555-5001");

        gatheringService.advanceToCheckIn(gathering.getId());
        voterService.checkIn(voter.getToken());
        gatheringService.openSession(gathering.getId());

        // No open voting items → close gathering
        gatheringService.closeGathering(gathering.getId());

        Gathering reloaded = gatheringService.getGathering(gathering.getId());
        assertThat(reloaded.getStatus()).isEqualTo(GatheringStatus.CLOSED);
    }
}
