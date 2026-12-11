package com.example.subject_competition_management_system.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.stream.Collectors;

@Entity
@Table(name = "team_recruitments")
public class TeamRecruitment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @Column(name = "requirement_desc", columnDefinition = "TEXT")
    private String requirementDesc;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "team_recruitment_tags",
            joinColumns = @JoinColumn(name = "recruitment_id"),
            inverseJoinColumns = @JoinColumn(name = "tag_id")
    )
    private java.util.Set<ExpertTag> requiredTagEntities = new java.util.HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "team_recruitment_capabilities",
            joinColumns = @JoinColumn(name = "recruitment_id"),
            inverseJoinColumns = @JoinColumn(name = "capability_id")
    )
    private java.util.Set<Tag> requiredCapabilityEntities = new java.util.LinkedHashSet<>();

    private Integer status = 1; // 1: Open, 0: Closed

    @Column(name = "create_time")
    private LocalDateTime createTime;

    @PrePersist
    protected void onCreate() {
        createTime = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Team getTeam() {
        return team;
    }

    public void setTeam(Team team) {
        this.team = team;
    }

    public String getRequirementDesc() {
        return requirementDesc;
    }

    public void setRequirementDesc(String requirementDesc) {
        this.requirementDesc = requirementDesc;
    }

    public java.util.Set<String> getRequiredTags() {
        return requiredTagEntities.stream()
                .map(ExpertTag::getName)
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
    }

    public void setRequiredTags(java.util.Set<String> requiredTags) {
        throw new UnsupportedOperationException("Use setRequiredTagEntities after resolving tag names.");
    }

    public java.util.Set<ExpertTag> getRequiredTagEntities() {
        return requiredTagEntities;
    }

    public void setRequiredTagEntities(java.util.Set<ExpertTag> requiredTagEntities) {
        this.requiredTagEntities = requiredTagEntities;
    }

    public java.util.Set<String> getRequiredCapabilities() {
        return requiredCapabilityEntities.stream()
                .map(Tag::getDisplayName)
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
    }

    public java.util.Set<Tag> getRequiredCapabilityEntities() {
        return requiredCapabilityEntities;
    }

    public void setRequiredCapabilityEntities(java.util.Set<Tag> requiredCapabilityEntities) {
        this.requiredCapabilityEntities = requiredCapabilityEntities;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }
}
