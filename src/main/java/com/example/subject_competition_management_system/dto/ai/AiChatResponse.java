package com.example.subject_competition_management_system.dto.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class AiChatResponse {
    private String reply;
    private AiAssistantMode mode;
    private AiResponseSource responseSource = AiResponseSource.FALLBACK;
    private boolean degraded;
    private String warning;
    private String assistantUid;
    private List<AiReferenceDto> references = new ArrayList<>();
    private List<String> suggestions = new ArrayList<>();
    private SkillAnalysisResponse skillAnalysis;
    private TeamSuggestionResponse teamSuggestion;
    private Boolean actionOnly;
    private String actionLabel;
    private String actionPath;
    private Map<String, String> actionQuery;

    private String modelName;

    private List<TeamOptionDto> teamOptions = new ArrayList<>();

    public String getReply() {
        return reply;
    }

    public void setReply(String reply) {
        this.reply = reply;
    }

    public AiAssistantMode getMode() {
        return mode;
    }

    public void setMode(AiAssistantMode mode) {
        this.mode = mode;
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

    public List<AiReferenceDto> getReferences() {
        return references;
    }

    public void setReferences(List<AiReferenceDto> references) {
        this.references = references;
    }

    public List<String> getSuggestions() {
        return suggestions;
    }

    public void setSuggestions(List<String> suggestions) {
        this.suggestions = suggestions;
    }

    public SkillAnalysisResponse getSkillAnalysis() {
        return skillAnalysis;
    }

    public void setSkillAnalysis(SkillAnalysisResponse skillAnalysis) {
        this.skillAnalysis = skillAnalysis;
    }

    public TeamSuggestionResponse getTeamSuggestion() {
        return teamSuggestion;
    }

    public void setTeamSuggestion(TeamSuggestionResponse teamSuggestion) {
        this.teamSuggestion = teamSuggestion;
    }

    public Boolean getActionOnly() {
        return actionOnly;
    }

    public void setActionOnly(Boolean actionOnly) {
        this.actionOnly = actionOnly;
    }

    public String getActionLabel() {
        return actionLabel;
    }

    public void setActionLabel(String actionLabel) {
        this.actionLabel = actionLabel;
    }

    public String getActionPath() {
        return actionPath;
    }

    public void setActionPath(String actionPath) {
        this.actionPath = actionPath;
    }

    public Map<String, String> getActionQuery() {
        return actionQuery;
    }

    public void setActionQuery(Map<String, String> actionQuery) {
        this.actionQuery = actionQuery;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public List<TeamOptionDto> getTeamOptions() {
        return teamOptions;
    }

    public void setTeamOptions(List<TeamOptionDto> teamOptions) {
        this.teamOptions = teamOptions;
    }

    public static class TeamOptionDto {
        private Long teamId;
        private String teamName;
        private String competitionTitle;

        public TeamOptionDto() {}

        public TeamOptionDto(Long teamId, String teamName, String competitionTitle) {
            this.teamId = teamId;
            this.teamName = teamName;
            this.competitionTitle = competitionTitle;
        }

        public Long getTeamId() { return teamId; }
        public void setTeamId(Long teamId) { this.teamId = teamId; }
        public String getTeamName() { return teamName; }
        public void setTeamName(String teamName) { this.teamName = teamName; }
        public String getCompetitionTitle() { return competitionTitle; }
        public void setCompetitionTitle(String competitionTitle) { this.competitionTitle = competitionTitle; }
    }
}
