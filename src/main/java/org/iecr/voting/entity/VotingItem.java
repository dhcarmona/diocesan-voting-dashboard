package org.iecr.voting.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.iecr.voting.enums.ApprovalDenominator;
import org.iecr.voting.enums.TieBehavior;
import org.iecr.voting.enums.VotingItemStatus;
import org.iecr.voting.enums.VotingItemType;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "voting_item")
public class VotingItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "gathering_id", nullable = false)
    private Gathering gathering;

    @NotNull
    @Column(nullable = false)
    private Integer sequence;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VotingItemType type;

    @NotBlank
    @Column(nullable = false)
    private String title;

    /** Full text of the resolution, or description of the position being filled. */
    @Column(columnDefinition = "TEXT")
    private String bodyText;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VotingItemStatus status = VotingItemStatus.PENDING;

    // --- Resolution-only fields ---

    /** Required percentage of votes for the resolution to pass (e.g. 50, 66). */
    private Integer approvalThresholdPct;

    /** Defines the denominator used when evaluating the approval threshold. */
    @Enumerated(EnumType.STRING)
    private ApprovalDenominator approvalDenominator;

    /** How a tie at the approval threshold is resolved. Defaults to STRICT_MAJORITY. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "VARCHAR(50) DEFAULT 'STRICT_MAJORITY'")
    private TieBehavior tieBehavior = TieBehavior.STRICT_MAJORITY;

    // --- Position-only fields ---

    /**
     * Manually set by the admin when a tie occurs and cannot be resolved by re-vote.
     * Intentionally nullable; only populated after the admin makes a declaration.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "declared_winner_option_id")
    private VotingOption declaredWinner;

    // --- Display ---

    /** When true, live vote counts are shown on the projector while voting is open.
     *  Should remain false for POSITION votes to preserve anonymity. */
    @Column(nullable = false)
    private boolean showLiveCounts = false;

    // --- Audit timestamps ---

    private LocalDateTime openedAt;
    private LocalDateTime closedAt;

    @OneToMany(mappedBy = "votingItem", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sequence ASC")
    private List<VotingOption> options = new ArrayList<>();

    public Long getId() { return id; }

    public Gathering getGathering() { return gathering; }
    public void setGathering(Gathering gathering) { this.gathering = gathering; }

    public Integer getSequence() { return sequence; }
    public void setSequence(Integer sequence) { this.sequence = sequence; }

    public VotingItemType getType() { return type; }
    public void setType(VotingItemType type) { this.type = type; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getBodyText() { return bodyText; }
    public void setBodyText(String bodyText) { this.bodyText = bodyText; }

    public VotingItemStatus getStatus() { return status; }
    public void setStatus(VotingItemStatus status) { this.status = status; }

    public Integer getApprovalThresholdPct() { return approvalThresholdPct; }
    public void setApprovalThresholdPct(Integer approvalThresholdPct) { this.approvalThresholdPct = approvalThresholdPct; }

    public ApprovalDenominator getApprovalDenominator() { return approvalDenominator; }
    public void setApprovalDenominator(ApprovalDenominator approvalDenominator) { this.approvalDenominator = approvalDenominator; }

    public TieBehavior getTieBehavior() { return tieBehavior; }
    public void setTieBehavior(TieBehavior tieBehavior) { this.tieBehavior = tieBehavior; }

    public VotingOption getDeclaredWinner() { return declaredWinner; }
    public void setDeclaredWinner(VotingOption declaredWinner) { this.declaredWinner = declaredWinner; }

    public boolean isShowLiveCounts() { return showLiveCounts; }
    public void setShowLiveCounts(boolean showLiveCounts) { this.showLiveCounts = showLiveCounts; }

    public LocalDateTime getOpenedAt() { return openedAt; }
    public void setOpenedAt(LocalDateTime openedAt) { this.openedAt = openedAt; }

    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }

    public List<VotingOption> getOptions() { return options; }
}
