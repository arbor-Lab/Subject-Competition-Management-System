package com.example.subject_competition_management_system.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_tag_facts")
public class UserTagFact extends BaseEntity {

    public static final String SOURCE_LEGACY_IMPORT = "LEGACY_IMPORT";
    public static final String SOURCE_USER_SELECTED = "USER_SELECTED";
    public static final String SOURCE_AWARD_GRANTED = "AWARD_GRANTED";
    public static final String SOURCE_ENDORSED = "ENDORSED";
    public static final String SOURCE_ADMIN_GRANTED = "ADMIN_GRANTED";
    public static final String SOURCE_SYSTEM_INFERRED = "SYSTEM_INFERRED";
    public static final String SOURCE_AI_AUTO = "AI_AUTO";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "capability_id", nullable = false)
    private Tag capability;

    @Column(nullable = false, length = 32)
    private String source = SOURCE_LEGACY_IMPORT;

    @Column(nullable = false)
    private Boolean selected = false;

    @Column(nullable = false)
    private Boolean verified = false;

    @Column(nullable = false)
    private Integer xp = 0;

    @Column(nullable = false)
    private Integer level = 0;

    @Column(nullable = false)
    private Double confidence = 0.0;

    @Column(name = "evidence_type", length = 64)
    private String evidenceType;

    @Column(name = "evidence_id", length = 128)
    private String evidenceId;

    @Column(name = "last_evidence_time")
    private LocalDateTime lastEvidenceTime;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Tag getCapability() {
        return capability;
    }

    public void setCapability(Tag capability) {
        this.capability = capability;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public Boolean getSelected() {
        return selected;
    }

    public void setSelected(Boolean selected) {
        this.selected = selected;
    }

    public Boolean getVerified() {
        return verified;
    }

    public void setVerified(Boolean verified) {
        this.verified = verified;
    }

    public Integer getXp() {
        return xp;
    }

    public void setXp(Integer xp) {
        this.xp = xp;
    }

    public Integer getLevel() {
        return level;
    }

    public void setLevel(Integer level) {
        this.level = level;
    }

    public Double getConfidence() {
        return confidence;
    }

    public void setConfidence(Double confidence) {
        this.confidence = confidence;
    }

    public String getEvidenceType() {
        return evidenceType;
    }

    public void setEvidenceType(String evidenceType) {
        this.evidenceType = evidenceType;
    }

    public String getEvidenceId() {
        return evidenceId;
    }

    public void setEvidenceId(String evidenceId) {
        this.evidenceId = evidenceId;
    }

    public LocalDateTime getLastEvidenceTime() {
        return lastEvidenceTime;
    }

    public void setLastEvidenceTime(LocalDateTime lastEvidenceTime) {
        this.lastEvidenceTime = lastEvidenceTime;
    }
}
