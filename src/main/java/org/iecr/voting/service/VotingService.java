package org.iecr.voting.service;

import org.iecr.voting.dto.AddOptionRequest;
import org.iecr.voting.dto.OptionCount;
import org.iecr.voting.dto.VotingResult;
import org.iecr.voting.entity.*;
import org.iecr.voting.enums.ApprovalDenominator;
import org.iecr.voting.enums.GatheringStatus;
import org.iecr.voting.enums.TieBehavior;
import org.iecr.voting.enums.VotingItemStatus;
import org.iecr.voting.enums.VotingItemType;
import org.iecr.voting.exception.*;
import org.iecr.voting.repository.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Transactional
public class VotingService {

    private final VotingItemRepository votingItemRepository;
    private final VotingOptionRepository votingOptionRepository;
    private final VoterParticipationRepository voterParticipationRepository;
    private final VoteRepository voteRepository;
    private final GatheringVoterRepository gatheringVoterRepository;
    private final GatheringRepository gatheringRepository;
    private final VotingEventPublisher eventPublisher;

    /** In-memory: gatheringId → itemId of the result currently pinned on the projector. */
    private final ConcurrentHashMap<Long, Long> pinnedProjectorItems = new ConcurrentHashMap<>();

    public VotingService(VotingItemRepository votingItemRepository,
                         VotingOptionRepository votingOptionRepository,
                         VoterParticipationRepository voterParticipationRepository,
                         VoteRepository voteRepository,
                         GatheringVoterRepository gatheringVoterRepository,
                         GatheringRepository gatheringRepository,
                         VotingEventPublisher eventPublisher) {
        this.votingItemRepository = votingItemRepository;
        this.votingOptionRepository = votingOptionRepository;
        this.voterParticipationRepository = voterParticipationRepository;
        this.voteRepository = voteRepository;
        this.gatheringVoterRepository = gatheringVoterRepository;
        this.gatheringRepository = gatheringRepository;
        this.eventPublisher = eventPublisher;
    }

    public VotingItem addVotingItem(Long gatheringId, VotingItemType type, String title, String bodyText,
                                    Integer approvalThresholdPct, ApprovalDenominator approvalDenominator,
                                    TieBehavior tieBehavior, boolean showLiveCounts) {
        Gathering gathering = gatheringRepository.findById(gatheringId)
                .orElseThrow(() -> new GatheringNotFoundException(gatheringId));

        if (type == VotingItemType.RESOLUTION) {
            if (approvalThresholdPct == null || approvalDenominator == null) {
                throw new InvalidGatheringStateException(
                        "RESOLUTION items require approvalThresholdPct and approvalDenominator");
            }
        }

        List<VotingItem> existing = votingItemRepository.findByGatheringOrderBySequenceAsc(gathering);
        int nextSequence = existing.stream()
                .mapToInt(VotingItem::getSequence)
                .max()
                .orElse(0) + 1;

        VotingItem item = new VotingItem();
        item.setGathering(gathering);
        item.setType(type);
        item.setTitle(title);
        item.setBodyText(bodyText);
        item.setApprovalThresholdPct(approvalThresholdPct);
        item.setApprovalDenominator(approvalDenominator);
        item.setTieBehavior(type == VotingItemType.RESOLUTION && tieBehavior != null ? tieBehavior : TieBehavior.STRICT_MAJORITY);
        item.setShowLiveCounts(showLiveCounts);
        item.setSequence(nextSequence);
        item.setStatus(VotingItemStatus.PENDING);

        return votingItemRepository.save(item);
    }

    public VotingOption addOption(Long itemId, String label, boolean isAffirmative, String color) {
        VotingItem item = votingItemRepository.findById(itemId)
                .orElseThrow(() -> new VotingItemNotFoundException(itemId));

        List<VotingOption> existing = votingOptionRepository.findByVotingItemOrderBySequenceAsc(item);
        int nextSequence = existing.stream()
                .mapToInt(VotingOption::getSequence)
                .max()
                .orElse(0) + 1;

        VotingOption option = new VotingOption();
        option.setVotingItem(item);
        option.setLabel(label);
        option.setSequence(nextSequence);
        option.setAffirmative(isAffirmative);
        option.setColor(color);

        return votingOptionRepository.save(option);
    }

    public VotingItem openVotingItem(Long itemId) {
        VotingItem item = votingItemRepository.findById(itemId)
                .orElseThrow(() -> new VotingItemNotFoundException(itemId));
        Gathering gathering = item.getGathering();

        if (gathering.getStatus() != GatheringStatus.IN_SESSION) {
            throw new InvalidGatheringStateException(
                    "Gathering must be IN_SESSION to open a voting item");
        }
        if (votingItemRepository.existsByGatheringAndStatus(gathering, VotingItemStatus.OPEN)) {
            throw new InvalidGatheringStateException("Another voting item is already open");
        }

        long registered = gatheringVoterRepository.countByGathering(gathering);
        long present = gatheringVoterRepository
                .countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(gathering);
        long required = (long) Math.ceil(registered * gathering.getAttendanceQuorumPct() / 100.0);
        if (present < required) {
            throw new QuorumNotMetException(present, required);
        }

        item.setStatus(VotingItemStatus.OPEN);
        item.setOpenedAt(LocalDateTime.now());
        VotingItem saved = votingItemRepository.save(item);
        try {
            eventPublisher.publishItemOpened(saved.getGathering().getId(), saved);
        } catch (Exception e) {
            // ignore
        }
        return saved;
    }

    public VotingItem closeVotingItem(Long itemId) {
        VotingItem item = votingItemRepository.findById(itemId)
                .orElseThrow(() -> new VotingItemNotFoundException(itemId));
        if (item.getStatus() != VotingItemStatus.OPEN) {
            throw new VotingNotOpenException(itemId);
        }
        item.setStatus(VotingItemStatus.CLOSED);
        item.setClosedAt(LocalDateTime.now());
        VotingItem saved = votingItemRepository.save(item);
        // Clear any manual pin so the projector always shows the freshly closed result
        pinnedProjectorItems.remove(saved.getGathering().getId());
        try {
            VotingResult result = getResults(itemId);
            eventPublisher.publishItemClosed(saved.getGathering().getId(), result);
        } catch (Exception e) {
            // ignore
        }
        return saved;
    }

    public VotingItem restartVotingItem(Long itemId) {
        VotingItem item = votingItemRepository.findById(itemId)
                .orElseThrow(() -> new VotingItemNotFoundException(itemId));
        if (item.getStatus() != VotingItemStatus.CLOSED) {
            throw new InvalidGatheringStateException("Only CLOSED items can be restarted");
        }
        Gathering gathering = item.getGathering();
        if (votingItemRepository.existsByGatheringAndStatus(gathering, VotingItemStatus.OPEN)) {
            throw new InvalidGatheringStateException("Another voting item is already open");
        }

        voteRepository.deleteByVotingItem(item);
        voterParticipationRepository.deleteByVotingItem(item);

        item.setStatus(VotingItemStatus.OPEN);
        item.setOpenedAt(LocalDateTime.now());
        item.setClosedAt(null);
        item.setDeclaredWinner(null);
        pinnedProjectorItems.remove(gathering.getId(), itemId);

        VotingItem saved = votingItemRepository.save(item);
        try {
            eventPublisher.publishItemOpened(saved.getGathering().getId(), saved);
        } catch (Exception e) {
            // ignore
        }
        return saved;
    }

    public void submitVote(String token, Long optionId) {
        GatheringVoter voter = gatheringVoterRepository.findByToken(token)
                .orElseThrow(() -> new VoterNotFoundException(token));

        VotingOption option = votingOptionRepository.findById(optionId)
                .orElseThrow(() -> new VotingOptionNotFoundException(optionId));

        VotingItem item = option.getVotingItem();

        if (item.getStatus() != VotingItemStatus.OPEN) {
            throw new VotingNotOpenException(item.getId());
        }

        if (!voter.getGathering().getId().equals(item.getGathering().getId())) {
            throw new InvalidGatheringStateException(
                    "Voter does not belong to this gathering's voting session");
        }

        if (voterParticipationRepository.existsByGatheringVoterAndVotingItem(voter, item)) {
            throw new AlreadyVotedException(voter.getId(), item.getId());
        }

        Vote vote = new Vote();
        vote.setVotingItem(item);
        vote.setVotingOption(option);
        vote.setSubmittedAt(LocalDateTime.now());
        voteRepository.save(vote);

        VoterParticipation participation = new VoterParticipation();
        participation.setGatheringVoter(voter);
        participation.setVotingItem(item);
        participation.setVotedAt(LocalDateTime.now());

        try {
            voterParticipationRepository.save(participation);
            voterParticipationRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new AlreadyVotedException(voter.getId(), item.getId());
        }

        try {
            long totalVotes = voteRepository.countByVotingItem(item);
            long present = gatheringVoterRepository
                    .countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(item.getGathering());
            eventPublisher.publishVoteReceived(item.getGathering().getId(), item.getId(),
                    (int) totalVotes, (int) present);
        } catch (Exception e) {
            // ignore
        }
    }

    public VotingResult getResults(Long itemId) {
        VotingItem item = votingItemRepository.findById(itemId)
                .orElseThrow(() -> new VotingItemNotFoundException(itemId));

        Gathering gathering = item.getGathering();
        List<VotingOption> options = votingOptionRepository.findByVotingItemOrderBySequenceAsc(item);

        long totalVotesCast = voteRepository.countByVotingItem(item);
        long present = gatheringVoterRepository
                .countByGatheringAndCheckedInAtIsNotNullAndDepartedAtIsNull(gathering);

        List<OptionCount> optionCounts = new ArrayList<>();
        for (VotingOption opt : options) {
            long count = voteRepository.countByVotingOption(opt);
            double pct = totalVotesCast == 0 ? 0.0 : count * 100.0 / totalVotesCast;
            optionCounts.add(new OptionCount(opt.getId(), opt.getLabel(), count, pct, opt.isAffirmative(), opt.getColor()));
        }

        Boolean passed = null;
        Long winnerOptionId = null;
        boolean hasTie = false;
        Long declaredWinnerId = item.getDeclaredWinner() != null ? item.getDeclaredWinner().getId() : null;

        if (item.getType() == VotingItemType.RESOLUTION) {
            OptionCount affirmative = optionCounts.stream()
                    .filter(OptionCount::isAffirmative)
                    .findFirst()
                    .orElse(null);

            long denominator = item.getApprovalDenominator() == ApprovalDenominator.VOTES_CAST
                    ? totalVotesCast : present;

            if (affirmative == null || denominator == 0) {
                passed = false;
            } else {
                double affirmativePct = affirmative.voteCount() * 100.0 / denominator;
                int threshold = item.getApprovalThresholdPct();
                boolean passedStrict = affirmativePct > threshold;
                boolean tieAtThreshold = !passedStrict && affirmativePct >= threshold;

                TieBehavior behavior = item.getTieBehavior() != null
                        ? item.getTieBehavior() : TieBehavior.STRICT_MAJORITY;

                if (tieAtThreshold) {
                    switch (behavior) {
                        case STRICT_MAJORITY -> passed = false;
                        case CHAIR_CASTING_VOTE -> {
                            hasTie = true;
                            if (item.getDeclaredWinner() != null) {
                                passed = item.getDeclaredWinner().isAffirmative();
                            }
                        }
                        default -> hasTie = true; // FORCE_REVOTE, TABLE_MOTION: passed stays null
                    }
                } else {
                    passed = passedStrict || affirmativePct > threshold;
                }
            }

        } else if (item.getType() == VotingItemType.POSITION) {
            long maxVotes = optionCounts.stream()
                    .mapToLong(OptionCount::voteCount)
                    .max()
                    .orElse(0);

            long topCount = optionCounts.stream()
                    .filter(oc -> oc.voteCount() == maxVotes)
                    .count();

            hasTie = topCount > 1;

            if (!hasTie) {
                winnerOptionId = optionCounts.stream()
                        .filter(oc -> oc.voteCount() == maxVotes)
                        .findFirst()
                        .map(OptionCount::optionId)
                        .orElse(null);
            }
        }

        return new VotingResult(
                item.getId(),
                item.getType(),
                item.getTitle(),
                item.getBodyText(),
                item.getStatus(),
                optionCounts,
                (int) totalVotesCast,
                (int) present,
                passed,
                winnerOptionId,
                hasTie,
                declaredWinnerId,
                item.getTieBehavior()
        );
    }

    public void declareTieWinner(Long itemId, Long optionId) {
        VotingItem item = votingItemRepository.findById(itemId)
                .orElseThrow(() -> new VotingItemNotFoundException(itemId));

        if (item.getStatus() != VotingItemStatus.CLOSED) {
            throw new InvalidGatheringStateException("declareTieWinner requires a CLOSED voting item");
        }
        boolean isResolutionWithChairVote = item.getType() == VotingItemType.RESOLUTION
                && item.getTieBehavior() == TieBehavior.CHAIR_CASTING_VOTE;
        if (item.getType() != VotingItemType.POSITION && !isResolutionWithChairVote) {
            throw new InvalidGatheringStateException(
                    "declareTieWinner requires a POSITION item or a RESOLUTION with CHAIR_CASTING_VOTE tie behavior");
        }

        VotingOption option = votingOptionRepository.findById(optionId)
                .orElseThrow(() -> new VotingOptionNotFoundException(optionId));

        if (!option.getVotingItem().getId().equals(itemId)) {
            throw new InvalidGatheringStateException(
                    "Option " + optionId + " does not belong to voting item " + itemId);
        }

        item.setDeclaredWinner(option);
        votingItemRepository.save(item);
        try {
            VotingResult result = getResults(itemId);
            eventPublisher.publishItemClosed(item.getGathering().getId(), result);
        } catch (Exception e) {
            // ignore
        }
    }

    @Transactional(readOnly = true)
    public List<VotingItem> getItemsForGathering(Long gatheringId) {
        Gathering gathering = gatheringRepository.findById(gatheringId)
                .orElseThrow(() -> new GatheringNotFoundException(gatheringId));
        return votingItemRepository.findByGatheringOrderBySequenceAsc(gathering);
    }

    @Transactional(readOnly = true)
    public Optional<VotingItem> getCurrentOpenItem(Long gatheringId) {
        Gathering gathering = gatheringRepository.findById(gatheringId)
                .orElseThrow(() -> new GatheringNotFoundException(gatheringId));
        return votingItemRepository.findByGatheringAndStatus(gathering, VotingItemStatus.OPEN);
    }

    @Transactional(readOnly = true)
    public Optional<VotingResult> getLastClosedResult(Long gatheringId) {
        Gathering gathering = gatheringRepository.findById(gatheringId)
                .orElseThrow(() -> new GatheringNotFoundException(gatheringId));
        return votingItemRepository
                .findTopByGatheringAndStatusOrderByClosedAtDesc(gathering, VotingItemStatus.CLOSED)
                .map(item -> getResults(item.getId()));
    }

    public void pinProjectorResult(Long gatheringId, Long itemId) {
        VotingItem item = votingItemRepository.findById(itemId)
                .orElseThrow(() -> new VotingItemNotFoundException(itemId));
        if (item.getStatus() != VotingItemStatus.CLOSED) {
            throw new InvalidGatheringStateException("Only CLOSED items can be pinned to the projector");
        }
        pinnedProjectorItems.put(gatheringId, itemId);
        eventPublisher.publishResultPinned(gatheringId, itemId);
    }

    @Transactional(readOnly = true)
    public Optional<VotingResult> getPinnedResult(Long gatheringId) {
        Long itemId = pinnedProjectorItems.get(gatheringId);
        if (itemId == null) return Optional.empty();
        return Optional.of(getResults(itemId));
    }

    @Transactional(readOnly = true)
    public List<VotingResult> getAllClosedResults(Long gatheringId) {
        Gathering gathering = gatheringRepository.findById(gatheringId)
                .orElseThrow(() -> new GatheringNotFoundException(gatheringId));
        return votingItemRepository.findByGatheringOrderBySequenceAsc(gathering).stream()
                .filter(item -> item.getStatus() == VotingItemStatus.CLOSED)
                .map(item -> getResults(item.getId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<VotingOption> getOptionsForItem(Long itemId) {
        VotingItem item = votingItemRepository.findById(itemId)
                .orElseThrow(() -> new VotingItemNotFoundException(itemId));
        return votingOptionRepository.findByVotingItemOrderBySequenceAsc(item);
    }

    public VotingItem updateVotingItem(Long itemId, VotingItemType type, String title, String bodyText,
                                        Integer approvalThresholdPct, ApprovalDenominator approvalDenominator,
                                        TieBehavior tieBehavior, List<AddOptionRequest> options) {
        VotingItem item = votingItemRepository.findById(itemId)
                .orElseThrow(() -> new VotingItemNotFoundException(itemId));
        if (item.getStatus() != VotingItemStatus.PENDING) {
            throw new InvalidGatheringStateException("Only PENDING items can be edited");
        }
        item.setType(type);
        item.setTitle(title);
        item.setBodyText(bodyText);
        if (type == VotingItemType.POSITION) {
            item.setApprovalThresholdPct(null);
            item.setApprovalDenominator(null);
            item.setTieBehavior(TieBehavior.STRICT_MAJORITY);
        } else {
            item.setApprovalThresholdPct(approvalThresholdPct);
            item.setApprovalDenominator(approvalDenominator);
            item.setTieBehavior(tieBehavior != null ? tieBehavior : TieBehavior.STRICT_MAJORITY);
        }
        List<VotingOption> existingOptions = votingOptionRepository.findByVotingItemOrderBySequenceAsc(item);
        votingOptionRepository.deleteAll(existingOptions);
        int seq = 1;
        for (AddOptionRequest opt : options) {
            VotingOption option = new VotingOption();
            option.setVotingItem(item);
            option.setLabel(opt.label());
            option.setSequence(seq++);
            option.setAffirmative(opt.isAffirmative());
            option.setColor(opt.color());
            votingOptionRepository.save(option);
        }
        return votingItemRepository.save(item);
    }

    public void deleteVotingItem(Long itemId) {
        VotingItem item = votingItemRepository.findById(itemId)
                .orElseThrow(() -> new VotingItemNotFoundException(itemId));
        if (item.getStatus() != VotingItemStatus.PENDING) {
            throw new InvalidGatheringStateException("Only PENDING items can be deleted");
        }
        votingOptionRepository.deleteAll(votingOptionRepository.findByVotingItemOrderBySequenceAsc(item));
        votingItemRepository.delete(item);
    }
}
