package org.iecr.voting.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * Records that a specific voter submitted a vote for a specific item.
 * Does NOT store what they voted for — see {@link Vote} for the anonymous choice record.
 */
@Entity
@Table(
    name = "voter_participation",
    uniqueConstraints = @UniqueConstraint(columnNames = {"gathering_voter_id", "voting_item_id"})
)
public class VoterParticipation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "gathering_voter_id", nullable = false)
    private GatheringVoter gatheringVoter;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "voting_item_id", nullable = false)
    private VotingItem votingItem;

    @Column(nullable = false)
    private LocalDateTime votedAt;

    public Long getId() { return id; }

    public GatheringVoter getGatheringVoter() { return gatheringVoter; }
    public void setGatheringVoter(GatheringVoter gatheringVoter) { this.gatheringVoter = gatheringVoter; }

    public VotingItem getVotingItem() { return votingItem; }
    public void setVotingItem(VotingItem votingItem) { this.votingItem = votingItem; }

    public LocalDateTime getVotedAt() { return votedAt; }
    public void setVotedAt(LocalDateTime votedAt) { this.votedAt = votedAt; }
}
