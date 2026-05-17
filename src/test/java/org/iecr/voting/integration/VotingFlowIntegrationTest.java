package org.iecr.voting.integration;

import org.iecr.voting.dto.OptionCount;
import org.iecr.voting.dto.VoterImportDto;
import org.iecr.voting.dto.VotingResult;
import org.iecr.voting.entity.*;
import org.iecr.voting.enums.ApprovalDenominator;
import org.iecr.voting.enums.GatheringStatus;
import org.iecr.voting.enums.TieBehavior;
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
                TieBehavior.STRICT_MAJORITY,
                false
        );

        VotingOption yesOption = votingService.addOption(resolutionItem.getId(), "Sí", true, null);
        VotingOption noOption = votingService.addOption(resolutionItem.getId(), "No", false, null);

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
                ApprovalDenominator.VOTES_CAST, TieBehavior.STRICT_MAJORITY, false);
        VotingOption opt = votingService.addOption(item.getId(), "Yes", true, null);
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
                50, ApprovalDenominator.VOTES_CAST, TieBehavior.STRICT_MAJORITY, false);
        VotingOption opt = votingService.addOption(item.getId(), "Aye", true, null);
        votingService.openVotingItem(item.getId());

        votingService.submitVote(voter.getToken(), opt.getId());

        // Both tables have exactly one record for this item
        assertThat(voterParticipationRepository.countByVotingItem(item)).isEqualTo(1);
        assertThat(voteRepository.countByVotingItem(item)).isEqualTo(1);

        // Vote has no voter reference at the type level
        List<Vote> votes = voteRepository.findByVotingItem(item);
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
                null, null, null, null, false);

        // Add 3 candidates
        VotingOption alice = votingService.addOption(positionItem.getId(), "Alice Smith", false, null);
        VotingOption bob   = votingService.addOption(positionItem.getId(), "Bob Jones", false, null);
        VotingOption carol = votingService.addOption(positionItem.getId(), "Carol Díaz", false, null);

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
                null, null, null, null, false);

        VotingOption candidate1 = votingService.addOption(positionItem.getId(), "Candidate One", false, null);
        VotingOption candidate2 = votingService.addOption(positionItem.getId(), "Candidate Two", false, null);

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
                null, 50, ApprovalDenominator.VOTES_CAST, TieBehavior.STRICT_MAJORITY, false);
        votingService.addOption(item.getId(), "Sí", true, null);
        votingService.addOption(item.getId(), "No", false, null);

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

        // RESOLUTION with 74% threshold over MEMBERS_PRESENT
        VotingItem resolution = votingService.addVotingItem(
                gathering.getId(), VotingItemType.RESOLUTION, "Special Resolution",
                null, 74, ApprovalDenominator.MEMBERS_PRESENT, TieBehavior.STRICT_MAJORITY, false);

        VotingOption si = votingService.addOption(resolution.getId(), "Sí", true, null);
        VotingOption no = votingService.addOption(resolution.getId(), "No", false, null);

        votingService.openVotingItem(resolution.getId());

        // 3 of 4 present vote "Sí" = 75% exactly → should PASS
        votingService.submitVote(voters.get(0).getToken(), si.getId());
        votingService.submitVote(voters.get(1).getToken(), si.getId());
        votingService.submitVote(voters.get(2).getToken(), si.getId());

        votingService.closeVotingItem(resolution.getId());

        VotingResult result = votingService.getResults(resolution.getId());
        assertThat(result.passed()).isTrue(); // 3/4 = 75.0 > 74
    }

    @Test
    void projector_showsMostRecentlyClosedItem_byTime_notSequence() {
        Gathering gathering = gatheringService.createGathering(
                "Ordering Test", LocalDate.now(), "Hall E", 50);

        List<GatheringVoter> voters = gatheringService.importVoters(gathering.getId(), List.of(
                new VoterImportDto("Voter1", "555-6001"),
                new VoterImportDto("Voter2", "555-6002")
        ));
        gatheringService.advanceToCheckIn(gathering.getId());
        voterService.checkIn(voters.get(0).getToken());
        voterService.checkIn(voters.get(1).getToken());
        gatheringService.openSession(gathering.getId());

        // itemA gets sequence 1, itemB gets sequence 2
        VotingItem itemA = votingService.addVotingItem(gathering.getId(), VotingItemType.RESOLUTION,
                "Item A", null, 50, ApprovalDenominator.VOTES_CAST, TieBehavior.STRICT_MAJORITY, false);
        VotingItem itemB = votingService.addVotingItem(gathering.getId(), VotingItemType.RESOLUTION,
                "Item B", null, 50, ApprovalDenominator.VOTES_CAST, TieBehavior.STRICT_MAJORITY, false);

        VotingOption siA = votingService.addOption(itemA.getId(), "Sí", true, null);
        votingService.addOption(itemA.getId(), "No", false, null);
        VotingOption siB = votingService.addOption(itemB.getId(), "Sí", true, null);
        votingService.addOption(itemB.getId(), "No", false, null);

        // Close itemB (higher sequence) first
        votingService.openVotingItem(itemB.getId());
        votingService.submitVote(voters.get(0).getToken(), siB.getId());
        votingService.closeVotingItem(itemB.getId());

        // Close itemA (lower sequence) second — it was closed more recently
        votingService.openVotingItem(itemA.getId());
        votingService.submitVote(voters.get(1).getToken(), siA.getId());
        votingService.closeVotingItem(itemA.getId());

        // getLastClosedResult should return itemA (most recently closed, even though lower sequence)
        VotingResult lastClosed = votingService.getLastClosedResult(gathering.getId()).orElseThrow();
        assertThat(lastClosed.itemId()).isEqualTo(itemA.getId());
        assertThat(lastClosed.title()).isEqualTo("Item A");
    }

    @Test
    void pinProjectorResult_isCleared_whenNewItemCloses() {
        Gathering gathering = gatheringService.createGathering(
                "Pin Clear Test", LocalDate.now(), "Hall F", 50);

        GatheringVoter voter = gatheringService.addVoter(gathering.getId(), "Voter", "555-7001");
        gatheringService.advanceToCheckIn(gathering.getId());
        voterService.checkIn(voter.getToken());
        gatheringService.openSession(gathering.getId());

        VotingItem item1 = votingService.addVotingItem(gathering.getId(), VotingItemType.RESOLUTION,
                "First Item", null, 50, ApprovalDenominator.VOTES_CAST, TieBehavior.STRICT_MAJORITY, false);
        VotingItem item2 = votingService.addVotingItem(gathering.getId(), VotingItemType.RESOLUTION,
                "Second Item", null, 50, ApprovalDenominator.VOTES_CAST, TieBehavior.STRICT_MAJORITY, false);

        VotingOption si1 = votingService.addOption(item1.getId(), "Sí", true, null);
        votingService.addOption(item1.getId(), "No", false, null);
        VotingOption si2 = votingService.addOption(item2.getId(), "Sí", true, null);
        votingService.addOption(item2.getId(), "No", false, null);

        // Close item1 and pin it
        votingService.openVotingItem(item1.getId());
        votingService.submitVote(voter.getToken(), si1.getId());
        votingService.closeVotingItem(item1.getId());
        votingService.pinProjectorResult(gathering.getId(), item1.getId());

        assertThat(votingService.getPinnedResult(gathering.getId())).isPresent();
        assertThat(votingService.getPinnedResult(gathering.getId()).get().itemId()).isEqualTo(item1.getId());

        // Close item2 — this should clear the pin
        votingService.openVotingItem(item2.getId());
        votingService.submitVote(voter.getToken(), si2.getId());
        votingService.closeVotingItem(item2.getId());

        assertThat(votingService.getPinnedResult(gathering.getId())).isEmpty();
        assertThat(votingService.getLastClosedResult(gathering.getId()).orElseThrow().itemId())
                .isEqualTo(item2.getId());
    }

    @Test
    void optionColor_persistedInVotingResults() {
        Gathering gathering = gatheringService.createGathering(
                "Color Test", LocalDate.now(), "Hall G", 50);

        GatheringVoter voter = gatheringService.addVoter(gathering.getId(), "Voter", "555-8001");
        gatheringService.advanceToCheckIn(gathering.getId());
        voterService.checkIn(voter.getToken());
        gatheringService.openSession(gathering.getId());

        VotingItem item = votingService.addVotingItem(gathering.getId(), VotingItemType.RESOLUTION,
                "Color Resolution", null, 50, ApprovalDenominator.VOTES_CAST, TieBehavior.STRICT_MAJORITY, false);

        VotingOption si = votingService.addOption(item.getId(), "Sí", true, "green");
        votingService.addOption(item.getId(), "No", false, "red");

        votingService.openVotingItem(item.getId());
        votingService.submitVote(voter.getToken(), si.getId());
        votingService.closeVotingItem(item.getId());

        VotingResult result = votingService.getResults(item.getId());

        assertThat(result.optionCounts().stream()
                .filter(c -> c.label().equals("Sí"))
                .findFirst().orElseThrow().color()).isEqualTo("green");
        assertThat(result.optionCounts().stream()
                .filter(c -> c.label().equals("No"))
                .findFirst().orElseThrow().color()).isEqualTo("red");
    }

    @Test
    void bodyText_includedInVotingResult() {
        Gathering gathering = gatheringService.createGathering(
                "BodyText Test", LocalDate.now(), "Hall H", 50);

        GatheringVoter voter = gatheringService.addVoter(gathering.getId(), "Voter", "555-9001");
        gatheringService.advanceToCheckIn(gathering.getId());
        voterService.checkIn(voter.getToken());
        gatheringService.openSession(gathering.getId());

        VotingItem item = votingService.addVotingItem(gathering.getId(), VotingItemType.RESOLUTION,
                "Motion Title", "This is the motion body text.",
                50, ApprovalDenominator.VOTES_CAST, TieBehavior.STRICT_MAJORITY, false);

        VotingOption si = votingService.addOption(item.getId(), "Sí", true, null);
        votingService.addOption(item.getId(), "No", false, null);

        votingService.openVotingItem(item.getId());
        votingService.submitVote(voter.getToken(), si.getId());
        votingService.closeVotingItem(item.getId());

        VotingResult result = votingService.getResults(item.getId());

        assertThat(result.title()).isEqualTo("Motion Title");
        assertThat(result.bodyText()).isEqualTo("This is the motion body text.");
    }

    @Test
    void tieBehavior_strictMajority_tieDoesNotPass() {
        Gathering gathering = gatheringService.createGathering(
                "Strict Majority Test", LocalDate.now(), "Hall I", 50);

        List<GatheringVoter> voters = gatheringService.importVoters(gathering.getId(), List.of(
                new VoterImportDto("Voter1", "555-1101"),
                new VoterImportDto("Voter2", "555-1102")
        ));
        gatheringService.advanceToCheckIn(gathering.getId());
        voterService.checkIn(voters.get(0).getToken());
        voterService.checkIn(voters.get(1).getToken());
        gatheringService.openSession(gathering.getId());

        // 50% threshold, STRICT_MAJORITY: exactly 50% should NOT pass
        VotingItem item = votingService.addVotingItem(gathering.getId(), VotingItemType.RESOLUTION,
                "Strict Majority Resolution", null,
                50, ApprovalDenominator.VOTES_CAST, TieBehavior.STRICT_MAJORITY, false);

        VotingOption si = votingService.addOption(item.getId(), "Sí", true, null);
        VotingOption no = votingService.addOption(item.getId(), "No", false, null);

        votingService.openVotingItem(item.getId());
        // 1 vote for "Sí", 1 vote for "No" → 1/2 = 50% exactly
        votingService.submitVote(voters.get(0).getToken(), si.getId());
        votingService.submitVote(voters.get(1).getToken(), no.getId());
        votingService.closeVotingItem(item.getId());

        VotingResult result = votingService.getResults(item.getId());

        assertThat(result.totalVotesCast()).isEqualTo(2);
        assertThat(result.passed()).isFalse(); // 50% == threshold but STRICT_MAJORITY requires > 50%
    }

    @Test
    void threeOptionResolution_optionCountsCorrect() {
        Gathering gathering = gatheringService.createGathering(
                "Three Option Test", LocalDate.now(), "Hall J", 50);

        List<GatheringVoter> voters = gatheringService.importVoters(gathering.getId(), List.of(
                new VoterImportDto("Voter1", "555-1201"),
                new VoterImportDto("Voter2", "555-1202"),
                new VoterImportDto("Voter3", "555-1203")
        ));
        gatheringService.advanceToCheckIn(gathering.getId());
        for (GatheringVoter v : voters) {
            voterService.checkIn(v.getToken());
        }
        gatheringService.openSession(gathering.getId());

        VotingItem item = votingService.addVotingItem(gathering.getId(), VotingItemType.RESOLUTION,
                "Three Option Resolution", null,
                50, ApprovalDenominator.VOTES_CAST, TieBehavior.STRICT_MAJORITY, false);

        VotingOption optA = votingService.addOption(item.getId(), "Option A", true, null);
        VotingOption optB = votingService.addOption(item.getId(), "Option B", false, null);
        VotingOption optC = votingService.addOption(item.getId(), "Option C", false, null);

        votingService.openVotingItem(item.getId());
        // 2 votes for C, 1 for A
        votingService.submitVote(voters.get(0).getToken(), optC.getId());
        votingService.submitVote(voters.get(1).getToken(), optC.getId());
        votingService.submitVote(voters.get(2).getToken(), optA.getId());
        votingService.closeVotingItem(item.getId());

        VotingResult result = votingService.getResults(item.getId());

        assertThat(result.totalVotesCast()).isEqualTo(3);
        assertThat(result.optionCounts().stream()
                .filter(c -> c.label().equals("Option C"))
                .findFirst().orElseThrow().voteCount()).isEqualTo(2);
        assertThat(result.optionCounts().stream()
                .filter(c -> c.label().equals("Option A"))
                .findFirst().orElseThrow().voteCount()).isEqualTo(1);
        // Option A (affirmative) gets 1/3 = 33% < 50% → resolution fails
        assertThat(result.passed()).isFalse();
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
