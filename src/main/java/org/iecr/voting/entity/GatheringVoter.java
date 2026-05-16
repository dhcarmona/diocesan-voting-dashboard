package org.iecr.voting.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

@Entity
@Table(name = "gathering_voter")
public class GatheringVoter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "gathering_id", nullable = false)
    private Gathering gathering;

    @NotBlank
    @Column(nullable = false)
    private String fullName;

    @Column
    private String phoneNumber;

    /** Unique opaque token embedded in the voter's QR code URL. */
    @Column(nullable = false, unique = true)
    private String token;

    /** Short alphanumeric code printed on the card as a fallback when QR scanning fails. */
    @Column(nullable = false, unique = true)
    private String backupCode;

    /** Set when the voter scans their QR card. Null means not yet arrived. */
    private LocalDateTime checkedInAt;

    /** Set when the admin marks the voter as departed mid-session. Null means still present. */
    private LocalDateTime departedAt;

    /** A voter is considered actively present when checked in and not yet departed. */
    @Transient
    public boolean isPresent() {
        return checkedInAt != null && departedAt == null;
    }

    public Long getId() { return id; }

    public Gathering getGathering() { return gathering; }
    public void setGathering(Gathering gathering) { this.gathering = gathering; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getPhoneNumber() { return phoneNumber; }
    public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }

    public String getBackupCode() { return backupCode; }
    public void setBackupCode(String backupCode) { this.backupCode = backupCode; }

    public LocalDateTime getCheckedInAt() { return checkedInAt; }
    public void setCheckedInAt(LocalDateTime checkedInAt) { this.checkedInAt = checkedInAt; }

    public LocalDateTime getDepartedAt() { return departedAt; }
    public void setDepartedAt(LocalDateTime departedAt) { this.departedAt = departedAt; }
}
