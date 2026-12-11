package com.example.subject_competition_management_system.dto.ai;

import java.util.ArrayList;
import java.util.List;

public class SkillAnalysisResponse {
    private String summary;
    private AiResponseSource responseSource = AiResponseSource.FALLBACK;
    private boolean degraded;
    private String warning;
    private String assistantUid;
    private List<String> strengths = new ArrayList<>();
    private List<String> weaknesses = new ArrayList<>();
    private List<String> suggestedTags = new ArrayList<>();
    private List<String> suitableCompetitionTypes = new ArrayList<>();
    private List<String> profileCompletionSuggestions = new ArrayList<>();
    private List<AiReferenceDto> references = new ArrayList<>();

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

    public List<String> getStrengths() {
        return strengths;
    }

    public void setStrengths(List<String> strengths) {
        this.strengths = strengths;
    }

    public List<String> getWeaknesses() {
        return weaknesses;
    }

    public void setWeaknesses(List<String> weaknesses) {
        this.weaknesses = weaknesses;
    }

    public List<String> getSuggestedTags() {
        return suggestedTags;
    }

    public void setSuggestedTags(List<String> suggestedTags) {
        this.suggestedTags = suggestedTags;
    }

    public List<String> getSuitableCompetitionTypes() {
        return suitableCompetitionTypes;
    }

    public void setSuitableCompetitionTypes(List<String> suitableCompetitionTypes) {
        this.suitableCompetitionTypes = suitableCompetitionTypes;
    }

    public List<String> getProfileCompletionSuggestions() {
        return profileCompletionSuggestions;
    }

    public void setProfileCompletionSuggestions(List<String> profileCompletionSuggestions) {
        this.profileCompletionSuggestions = profileCompletionSuggestions;
    }

    public List<AiReferenceDto> getReferences() {
        return references;
    }

    public void setReferences(List<AiReferenceDto> references) {
        this.references = references;
    }
}
