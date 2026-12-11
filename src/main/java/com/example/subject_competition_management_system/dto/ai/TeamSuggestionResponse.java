package com.example.subject_competition_management_system.dto.ai;

import com.example.subject_competition_management_system.dto.recommendation.TeammateRecommendationResponse;

import java.util.ArrayList;
import java.util.List;

public class TeamSuggestionResponse {
    private Long teamId;
    private Long recruitmentId;
    private String summary;
    private AiResponseSource responseSource = AiResponseSource.FALLBACK;
    private boolean degraded;
    private String warning;
    private String assistantUid;
    private List<String> missingSkills = new ArrayList<>();
    private List<String> nextSteps = new ArrayList<>();
    private List<AiReferenceDto> references = new ArrayList<>();
    private List<TeammateRecommendationResponse> recommendations = new ArrayList<>();

    public Long getTeamId() {
        return teamId;
    }

    public void setTeamId(Long teamId) {
        this.teamId = teamId;
    }

    public Long getRecruitmentId() {
        return recruitmentId;
    }

    public void setRecruitmentId(Long recruitmentId) {
        this.recruitmentId = recruitmentId;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public AiResponseSource getResponseSource() {
        return responseSource;
    }

    public void setResponseSource(AiResponseSource responseSource) {
        this.responseSource = responseSource;
    }

    public boolean isDegraded() {
        return degraded;
    }

    public void setDegraded(boolean degraded) {
        this.degraded = degraded;
    }

    public String getWarning() {
        return warning;
    }

    public void setWarning(String warning) {
        this.warning = warning;
    }

    public String getAssistantUid() {
        return assistantUid;
    }

    public void setAssistantUid(String assistantUid) {
        this.assistantUid = assistantUid;
    }

    public List<String> getMissingSkills() {
        return missingSkills;
    }

    public void setMissingSkills(List<String> missingSkills) {
        this.missingSkills = missingSkills;
    }

    public List<String> getNextSteps() {
        return nextSteps;
    }

    public void setNextSteps(List<String> nextSteps) {
        this.nextSteps = nextSteps;
    }

    public List<AiReferenceDto> getReferences() {
        return references;
    }

    public void setReferences(List<AiReferenceDto> references) {
        this.references = references;
    }

    public List<TeammateRecommendationResponse> getRecommendations() {
        return recommendations;
    }

    public void setRecommendations(List<TeammateRecommendationResponse> recommendations) {
        this.recommendations = recommendations;
    }
}
