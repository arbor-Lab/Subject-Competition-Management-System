package com.example.subject_competition_management_system.dto.competition;

import com.example.subject_competition_management_system.dto.tag.TagLiteDto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class CompetitionResponse {
    private Long id;
    private String title;
    private String coverUrl;
    private String type;
    private String level;
    private String hostUnit;
    private String description;
    private String rules;
    private String status;
    private String createdBy;
    private Long departmentId;
    private String departmentName;
    private LocalDateTime regStartTime;
    private LocalDateTime regEndTime;
    private LocalDateTime compStartTime;
    private LocalDateTime compEndTime;
    private LocalDateTime reviewStartTime;
    private LocalDateTime reviewEndTime;
    private LocalDateTime conclusionTime;
    private LocalDateTime createTime;
    private Integer maxParticipants;
    private Integer minTeamMembers;
    private List<Map<String, Object>> scoringParams;
    private List<Map<String, Object>> awardParams;
    private List<String> tags;
    private Set<String> expertTags;
    private List<TagLiteDto> domains;
    private List<TagLiteDto> suggestedCapabilities;
    private Double matchScore;
    private String matchReason;

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getCoverUrl() { return coverUrl; }
    public void setCoverUrl(String coverUrl) { this.coverUrl = coverUrl; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }

    public String getHostUnit() { return hostUnit; }
    public void setHostUnit(String hostUnit) { this.hostUnit = hostUnit; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getRules() { return rules; }
    public void setRules(String rules) { this.rules = rules; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }

    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }

    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }

    public LocalDateTime getRegStartTime() { return regStartTime; }
    public void setRegStartTime(LocalDateTime regStartTime) { this.regStartTime = regStartTime; }

    public LocalDateTime getRegEndTime() { return regEndTime; }
    public void setRegEndTime(LocalDateTime regEndTime) { this.regEndTime = regEndTime; }

    public LocalDateTime getCompStartTime() { return compStartTime; }
    public void setCompStartTime(LocalDateTime compStartTime) { this.compStartTime = compStartTime; }

    public LocalDateTime getCompEndTime() { return compEndTime; }
    public void setCompEndTime(LocalDateTime compEndTime) { this.compEndTime = compEndTime; }

    public LocalDateTime getReviewStartTime() { return reviewStartTime; }
    public void setReviewStartTime(LocalDateTime reviewStartTime) { this.reviewStartTime = reviewStartTime; }

    public LocalDateTime getReviewEndTime() { return reviewEndTime; }
    public void setReviewEndTime(LocalDateTime reviewEndTime) { this.reviewEndTime = reviewEndTime; }

    public LocalDateTime getConclusionTime() { return conclusionTime; }
    public void setConclusionTime(LocalDateTime conclusionTime) { this.conclusionTime = conclusionTime; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public Integer getMaxParticipants() { return maxParticipants; }
    public void setMaxParticipants(Integer maxParticipants) { this.maxParticipants = maxParticipants; }

    public Integer getMinTeamMembers() { return minTeamMembers; }
    public void setMinTeamMembers(Integer minTeamMembers) { this.minTeamMembers = minTeamMembers; }

    public List<Map<String, Object>> getScoringParams() { return scoringParams; }
    public void setScoringParams(List<Map<String, Object>> scoringParams) { this.scoringParams = scoringParams; }

    public List<Map<String, Object>> getAwardParams() { return awardParams; }
    public void setAwardParams(List<Map<String, Object>> awardParams) { this.awardParams = awardParams; }

    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags; }

    public Set<String> getExpertTags() { return expertTags; }
    public void setExpertTags(Set<String> expertTags) { this.expertTags = expertTags; }

    public List<TagLiteDto> getDomains() { return domains; }
    public void setDomains(List<TagLiteDto> domains) { this.domains = domains; }

    public List<TagLiteDto> getSuggestedCapabilities() { return suggestedCapabilities; }
    public void setSuggestedCapabilities(List<TagLiteDto> suggestedCapabilities) { this.suggestedCapabilities = suggestedCapabilities; }

    public Double getMatchScore() { return matchScore; }
    public void setMatchScore(Double matchScore) { this.matchScore = matchScore; }

    public String getMatchReason() { return matchReason; }
    public void setMatchReason(String matchReason) { this.matchReason = matchReason; }
}
