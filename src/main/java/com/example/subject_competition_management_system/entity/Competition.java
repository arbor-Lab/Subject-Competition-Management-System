package com.example.subject_competition_management_system.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "competitions")
public class Competition extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String coverUrl;

    @Column(nullable = false)
    private String type;

    @Column(nullable = false)
    private String level;

    @Column(nullable = false)
    private String hostUnit;

    @Lob
    @Column(nullable = false)
    private String description;

    @Lob
    @Column(nullable = false)
    private String rules;

    // Status Constants
    public static final String STATUS_PUBLISHED = "PUBLISHED";
    public static final String STATUS_REGISTRATION = "REGISTRATION";
    public static final String STATUS_PREPARING = "PREPARING";
    public static final String STATUS_ONGOING = "ONGOING";
    public static final String STATUS_REVIEWING = "REVIEWING";
    public static final String STATUS_RESULT_ANNOUNCED = "RESULT_ANNOUNCED";
    public static final String STATUS_ENDED = "ENDED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    @Column(nullable = false)
    private String status = STATUS_PUBLISHED; // PUBLISHED, REGISTRATION, PREPARING, ONGOING, REVIEWING, RESULT_ANNOUNCED, ENDED, CANCELLED

    @Column(name = "created_by", nullable = false, length = 10)
    private String createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    @Column(nullable = false)
    private LocalDateTime regStartTime;

    @Column(nullable = false)
    private LocalDateTime regEndTime;

    @Column(nullable = false)
    private LocalDateTime compStartTime;

    @Column(nullable = false)
    private LocalDateTime compEndTime;

    @Column(nullable = false)
    private LocalDateTime reviewStartTime;

    @Column(nullable = false)
    private LocalDateTime reviewEndTime;

    @Column(nullable = false)
    private LocalDateTime conclusionTime;

    @Column(columnDefinition = "int default 5", nullable = false)
    private Integer maxParticipants = 5;

    @Column(columnDefinition = "int default 1", nullable = false)
    private Integer minTeamMembers = 1;

    @OneToMany(mappedBy = "competition", cascade = CascadeType.ALL, orphanRemoval = true)
    private java.util.List<CompetitionScoringItem> scoringItems = new java.util.ArrayList<>();

    @OneToMany(mappedBy = "competition", cascade = CascadeType.ALL, orphanRemoval = true)
    private java.util.List<CompetitionAward> awards = new java.util.ArrayList<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "competition_expert_tags",
            joinColumns = @JoinColumn(name = "competition_id"),
            inverseJoinColumns = @JoinColumn(name = "tag_id")
    )
    private java.util.Set<ExpertTag> expertTags = new java.util.HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "competition_domains",
            joinColumns = @JoinColumn(name = "competition_id"),
            inverseJoinColumns = @JoinColumn(name = "domain_id")
    )
    private java.util.Set<Tag> domainTags = new java.util.LinkedHashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "competition_capabilities",
            joinColumns = @JoinColumn(name = "competition_id"),
            inverseJoinColumns = @JoinColumn(name = "capability_id")
    )
    private java.util.Set<Tag> capabilityTags = new java.util.LinkedHashSet<>();

    @Column(name = "tag_source", length = 32)
    private String tagSource;

    @Column(name = "tag_confidence")
    private Double tagConfidence;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCoverUrl() {
        return coverUrl;
    }

    public void setCoverUrl(String coverUrl) {
        this.coverUrl = coverUrl;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getLevel() {
        return level;
    }

    public void setLevel(String level) {
        this.level = level;
    }

    public String getHostUnit() {
        return hostUnit;
    }

    public void setHostUnit(String hostUnit) {
        this.hostUnit = hostUnit;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getRules() {
        return rules;
    }

    public void setRules(String rules) {
        this.rules = rules;
    }

    public Integer getMaxParticipants() {
        return maxParticipants;
    }

    public void setMaxParticipants(Integer maxParticipants) {
        this.maxParticipants = maxParticipants;
    }

    public Integer getMinTeamMembers() {
        return minTeamMembers;
    }

    public void setMinTeamMembers(Integer minTeamMembers) {
        this.minTeamMembers = minTeamMembers;
    }

    public java.util.List<CompetitionScoringItem> getScoringItems() {
        return scoringItems;
    }

    public void setScoringItems(java.util.List<CompetitionScoringItem> scoringItems) {
        this.scoringItems = scoringItems;
    }

    public java.util.List<CompetitionAward> getAwards() {
        return awards;
    }

    public void setAwards(java.util.List<CompetitionAward> awards) {
        this.awards = awards;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public Department getDepartment() {
        return department;
    }

    public void setDepartment(Department department) {
        this.department = department;
    }

    public LocalDateTime getRegStartTime() {
        return regStartTime;
    }

    public void setRegStartTime(LocalDateTime regStartTime) {
        this.regStartTime = regStartTime;
    }

    public LocalDateTime getRegEndTime() {
        return regEndTime;
    }

    public void setRegEndTime(LocalDateTime regEndTime) {
        this.regEndTime = regEndTime;
    }

    public LocalDateTime getCompStartTime() {
        return compStartTime;
    }

    public void setCompStartTime(LocalDateTime compStartTime) {
        this.compStartTime = compStartTime;
    }

    public LocalDateTime getCompEndTime() {
        return compEndTime;
    }

    public void setCompEndTime(LocalDateTime compEndTime) {
        this.compEndTime = compEndTime;
    }

    public LocalDateTime getReviewStartTime() {
        return reviewStartTime;
    }

    public void setReviewStartTime(LocalDateTime reviewStartTime) {
        this.reviewStartTime = reviewStartTime;
    }

    public LocalDateTime getReviewEndTime() { return reviewEndTime; }
    public void setReviewEndTime(LocalDateTime reviewEndTime) { this.reviewEndTime = reviewEndTime; }

    public LocalDateTime getConclusionTime() { return conclusionTime; }

    public void setConclusionTime(LocalDateTime conclusionTime) {
        this.conclusionTime = conclusionTime;
    }

    public java.util.Set<ExpertTag> getExpertTags() {
        return expertTags;
    }

    public void setExpertTags(java.util.Set<ExpertTag> expertTags) {
        this.expertTags = expertTags;
    }

    public java.util.Set<Tag> getDomainTags() {
        return domainTags;
    }

    public void setDomainTags(java.util.Set<Tag> domainTags) {
        this.domainTags = domainTags;
    }

    public java.util.Set<Tag> getCapabilityTags() {
        return capabilityTags;
    }

    public void setCapabilityTags(java.util.Set<Tag> capabilityTags) {
        this.capabilityTags = capabilityTags;
    }

    public String getTagSource() {
        return tagSource;
    }

    public void setTagSource(String tagSource) {
        this.tagSource = tagSource;
    }

    public Double getTagConfidence() {
        return tagConfidence;
    }

    public void setTagConfidence(Double tagConfidence) {
        this.tagConfidence = tagConfidence;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Competition that = (Competition) o;
        return Objects.equals(id, that.id) && Objects.equals(title, that.title);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, title);
    }
}
