package org.iecr.voting.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Entity
@Table(name = "voting_option")
public class VotingOption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "voting_item_id", nullable = false)
    private VotingItem votingItem;

    @NotBlank
    @Column(nullable = false)
    private String label;

    @NotNull
    @Column(nullable = false)
    private Integer sequence;

    /** Marks which option represents the "yes/pass" vote for RESOLUTION items. */
    @Column(name = "is_affirmative", nullable = false)
    private boolean isAffirmative = false;

    @Column(nullable = true)
    private String color;

    public Long getId() { return id; }

    public VotingItem getVotingItem() { return votingItem; }
    public void setVotingItem(VotingItem votingItem) { this.votingItem = votingItem; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public Integer getSequence() { return sequence; }
    public void setSequence(Integer sequence) { this.sequence = sequence; }

    public boolean isAffirmative() { return isAffirmative; }
    public void setAffirmative(boolean affirmative) { isAffirmative = affirmative; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
}
