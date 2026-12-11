package com.example.subject_competition_management_system.dto.work;

import java.util.List;

public class WorkResponse {
    private Long id;
    private Long teamId;
    private String teamName;
    private Long competitionId;
    private String competitionTitle;
    private String title;
    private String description;
    private String fileUrl;
    private String status;
    private Double score;
    private String feedback;
    private Boolean isReviewedByMe;
    private List<WorkVersionResponse> versions;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTeamId() {
        return teamId;
    }

    public void setTeamId(Long teamId) {
        this.teamId = teamId;
    }

    public String getTeamName() {
        return teamName;
    }

    public void setTeamName(String teamName) {
        this.teamName = teamName;
    }

    public Long getCompetitionId() {
        return competitionId;
    }

    public void setCompetitionId(Long competitionId) {
        this.competitionId = competitionId;
    }

    public String getCompetitionTitle() {
        return competitionTitle;
    }

    public void setCompetitionTitle(String competitionTitle) {
        this.competitionTitle = competitionTitle;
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
        return score;
    }

    public void setScore(Double score) {
        this.score = score;
    }

    public String getFeedback() {
        return feedback;
    }

    public void setFeedback(String feedback) {
        this.feedback = feedback;
    }

    public Boolean getIsReviewedByMe() {
        return isReviewedByMe;
    }

    public void setIsReviewedByMe(Boolean isReviewedByMe) {
        this.isReviewedByMe = isReviewedByMe;
    }

    public List<WorkVersionResponse> getVersions() {
        return versions;
    }

    public void setVersions(List<WorkVersionResponse> versions) {
        this.versions = versions;
    }
}
