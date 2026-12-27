package com.example.subject_competition_management_system.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Entity
@Table(name = "works")
public class Work extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @Column(nullable = false)
    private String title;

    @Lob
    private String description;

    @Column(name = "file_url")
    private String fileUrl; // URL to the uploaded work file

    private String status; // SUBMITTED, REVIEWING, GRADED

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "domain_id")
    private Tag domainTag;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "work_capabilities",
            joinColumns = @JoinColumn(name = "work_id"),
            inverseJoinColumns = @JoinColumn(name = "capability_id")
    )
    private Set<Tag> capabilityTags = new LinkedHashSet<>();

    @Column(name = "tag_source", length = 32)
    private String tagSource;

    @Column(name = "tag_confidence")
    private Double tagConfidence;

    @OneToMany(mappedBy = "work", fetch = FetchType.LAZY)
    private List<Review> reviews = new ArrayList<>();

    @Transient
    private Double scoreOverride;

    @Transient
    private String feedbackOverride;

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

    public Competition getCompetition() {
        return team != null ? team.getCompetition() : null;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getFileUrl() {
        return fileUrl;
    }

    public void setFileUrl(String fileUrl) {
        this.fileUrl = fileUrl;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Double getScore() {
        if (scoreOverride != null) {
            return scoreOverride;
        }
        if (reviews == null || reviews.isEmpty()) {
            return null;
        }
        java.util.OptionalDouble average = reviews.stream()
                .map(Review::getScore)
                .filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue)
                .average();
        return average.isPresent() ? average.getAsDouble() : null;
    }

    public void setScore(Double score) {
        this.scoreOverride = score;
    }

    public String getFeedback() {
        if (feedbackOverride != null) {
            return feedbackOverride;
        }
        if (reviews == null || reviews.isEmpty()) {
            return null;
        }
        String aggregated = reviews.stream()
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(Review::getCreateTime, Comparator.nullsLast(Comparator.naturalOrder())).reversed())
                .map(Review::getComment)
                .filter(comment -> comment != null && !comment.isBlank())
                .distinct()
                .collect(Collectors.joining("\n\n"));
        return aggregated.isBlank() ? null : aggregated;
    }

    public void setFeedback(String feedback) {
        this.feedbackOverride = feedback;
    }

    public List<Review> getReviews() {
        return reviews;
    }

    public void setReviews(List<Review> reviews) {
        this.reviews = reviews;
    }

    public Tag getDomainTag() {
        return domainTag;
    }

    public void setDomainTag(Tag domainTag) {
        this.domainTag = domainTag;
    }

    public Set<Tag> getCapabilityTags() {
        return capabilityTags;
    }

    public void setCapabilityTags(Set<Tag> capabilityTags) {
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
        Work work = (Work) o;
        return Objects.equals(id, work.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
