package org.iecr.voting.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * Records an anonymous vote choice for a voting item.
 * Intentionally contains NO reference to GatheringVoter — individual votes must
 * never be attributable to a specific voter. Participation tracking (who voted,
 * not what they chose) is handled separately in {@link VoterParticipation}.
 */
@Entity
@Table(name = "vote")
public class Vote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "voting_item_id", nullable = false)
    private VotingItem votingItem;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "voting_option_id", nullable = false)
    private VotingOption votingOption;

    @Column(nullable = false)
    private LocalDateTime submittedAt;

    public Long getId() { return id; }

    public VotingItem getVotingItem() { return votingItem; }
    public void setVotingItem(VotingItem votingItem) { this.votingItem = votingItem; }

    public VotingOption getVotingOption() { return votingOption; }
    public void setVotingOption(VotingOption votingOption) { this.votingOption = votingOption; }

    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
}
