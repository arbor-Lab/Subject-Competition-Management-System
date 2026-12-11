package com.example.subject_competition_management_system.dto.ai;

import jakarta.validation.constraints.NotBlank;

public class AiChatRequest {

    @NotBlank(message = "消息内容不能为空")
    private String message;

    private AiAssistantMode mode = AiAssistantMode.CONSULT;

    private Long teamId;

    private Long competitionId;

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public AiAssistantMode getMode() {
        return mode;
    }

    public void setMode(AiAssistantMode mode) {
        this.mode = mode;
    }

    public Long getTeamId() {
        return teamId;
    }

    public void setTeamId(Long teamId) {
        this.teamId = teamId;
    }

    public Long getCompetitionId() {
        return competitionId;
    }

    public void setCompetitionId(Long competitionId) {
        this.competitionId = competitionId;
    }
}
