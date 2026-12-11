package com.example.subject_competition_management_system.dto.competition;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public class CompetitionRequest {
    @NotBlank
    private String title;
    
    @NotBlank
    private String coverUrl;
    
    @NotBlank
    private String type; // Subject, Innovation, etc.
    
    @NotBlank
    private String level; // School, Provincial, National
    
    @NotBlank
    private String hostUnit;
    
    @NotBlank
    private String description;

    @NotBlank
    private String rules;

    @NotBlank
    private String regStartTime;
    
    @NotBlank
    private String regEndTime;
    
    @NotBlank
    private String compStartTime;
    
    @NotBlank
    private String compEndTime;

    @NotBlank
    private String reviewStartTime;

    @NotBlank
    private String reviewEndTime;

    @NotBlank
    private String conclusionTime;

    private List<String> tags;

    @jakarta.validation.constraints.NotNull
    private Integer minTeamMembers;

    @jakarta.validation.constraints.NotNull
    private Integer maxParticipants;

    @NotEmpty(message = "评分标准不能为空")
    private List<java.util.Map<String, Object>> scoringParams;
    
    @NotEmpty(message = "奖项设置不能为空")
    private List<java.util.Map<String, Object>> awardParams;

    private Long departmentId;
    private java.util.Set<Long> expertTagIds;
    private java.util.List<Long> domainIds;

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

    public String getRegStartTime() {
        return regStartTime;
    }

    public void setRegStartTime(String regStartTime) {
        this.regStartTime = regStartTime;
    }

    public String getRegEndTime() {
        return regEndTime;
    }

    public void setRegEndTime(String regEndTime) {
        this.regEndTime = regEndTime;
    }

    public String getCompStartTime() {
        return compStartTime;
    }

    public void setCompStartTime(String compStartTime) {
        this.compStartTime = compStartTime;
    }

    public String getCompEndTime() {
        return compEndTime;
    }

    public void setCompEndTime(String compEndTime) {
        this.compEndTime = compEndTime;
    }

    public String getReviewStartTime() {
        return reviewStartTime;
    }

    public void setReviewStartTime(String reviewStartTime) {
        this.reviewStartTime = reviewStartTime;
    }

    public String getReviewEndTime() {
        return reviewEndTime;
    }

    public void setReviewEndTime(String reviewEndTime) {
        this.reviewEndTime = reviewEndTime;
    }

    public String getConclusionTime() {
        return conclusionTime;
    }

    public void setConclusionTime(String conclusionTime) {
        this.conclusionTime = conclusionTime;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags;
    }

    public Integer getMinTeamMembers() {
        return minTeamMembers;
    }

    public void setMinTeamMembers(Integer minTeamMembers) {
        this.minTeamMembers = minTeamMembers;
    }

    public Integer getMaxParticipants() {
        return maxParticipants;
    }

    public void setMaxParticipants(Integer maxParticipants) {
        this.maxParticipants = maxParticipants;
    }

    public List<java.util.Map<String, Object>> getScoringParams() {
        return scoringParams;
    }

    public void setScoringParams(List<java.util.Map<String, Object>> scoringParams) {
        this.scoringParams = scoringParams;
    }

    public List<java.util.Map<String, Object>> getAwardParams() {
        return awardParams;
    }

    public void setAwardParams(List<java.util.Map<String, Object>> awardParams) {
        this.awardParams = awardParams;
    }

    public Long getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(Long departmentId) {
        this.departmentId = departmentId;
    }

    public java.util.Set<Long> getExpertTagIds() {
        return expertTagIds;
    }

    public void setExpertTagIds(java.util.Set<Long> expertTagIds) {
        this.expertTagIds = expertTagIds;
    }

    public java.util.List<Long> getDomainIds() {
        return domainIds;
    }

    public void setDomainIds(java.util.List<Long> domainIds) {
        this.domainIds = domainIds;
    }
}
