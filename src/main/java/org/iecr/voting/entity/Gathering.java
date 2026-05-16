package org.iecr.voting.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.iecr.voting.enums.GatheringStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "gathering")
public class Gathering {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false)
    private String name;

    @NotNull
    @Column(nullable = false)
    private LocalDate date;

    private String location;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GatheringStatus status = GatheringStatus.SETUP;

    /** Minimum percentage of registered voters that must be checked in for the session to open. */
    @NotNull
    @Column(nullable = false)
    private Integer attendanceQuorumPct;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "gathering", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("fullName ASC")
    private List<GatheringVoter> voters = new ArrayList<>();

    @OneToMany(mappedBy = "gathering", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sequence ASC")
    private List<VotingItem> votingItems = new ArrayList<>();

    @PrePersist
    private void prePersist() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public GatheringStatus getStatus() { return status; }
    public void setStatus(GatheringStatus status) { this.status = status; }

    public Integer getAttendanceQuorumPct() { return attendanceQuorumPct; }
    public void setAttendanceQuorumPct(Integer attendanceQuorumPct) { this.attendanceQuorumPct = attendanceQuorumPct; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    public List<GatheringVoter> getVoters() { return voters; }

    public List<VotingItem> getVotingItems() { return votingItems; }
}
