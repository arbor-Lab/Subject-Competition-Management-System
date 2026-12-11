package com.example.subject_competition_management_system.dto.team;

import java.util.List;

public class RecruitmentRequest {
    private Long teamId;
    private String requirementDesc;
    private List<String> requiredTags;
    private List<Long> requiredCapabilityIds;

    // Getters and Setters
    public Long getTeamId() {
        return teamId;
    }

    public void setTeamId(Long teamId) {
        this.teamId = teamId;
    }

    public String getRequirementDesc() {
        return requirementDesc;
    }

    public void setRequirementDesc(String requirementDesc) {
        this.requirementDesc = requirementDesc;
    }

    public List<String> getRequiredTags() {
        return requiredTags;
    }

    public void setRequiredTags(List<String> requiredTags) {
        this.requiredTags = requiredTags;
    }

    public List<Long> getRequiredCapabilityIds() {
        return requiredCapabilityIds;
    }

    public void setRequiredCapabilityIds(List<Long> requiredCapabilityIds) {
        this.requiredCapabilityIds = requiredCapabilityIds;
    }
}
