package com.example.subject_competition_management_system.dto.team;

import com.example.subject_competition_management_system.dto.tag.TagLiteDto;

import java.time.LocalDateTime;
import java.util.List;

public class RecruitmentResponse {
    private Long id;
    private Long teamId;
    private String teamName;
    private String captainUid;
    private String captainName;
    private String captainAvatar;
    private java.util.List<String> captainRoles;
    private String competitionTitle;
    private Long competitionId;
    private Boolean registrationClosed;
    private String requirementDesc;
    private List<String> requiredTags;
    private List<TagLiteDto> requiredCapabilities;
    private Integer status;
    private LocalDateTime createTime;

    // Getters and Setters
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

    public String getCaptainUid() {
        return captainUid;
    }

    public void setCaptainUid(String captainUid) {
        this.captainUid = captainUid;
    }

    public String getCaptainName() {
        return captainName;
    }

    public void setCaptainName(String captainName) {
        this.captainName = captainName;
    }

    public String getCaptainAvatar() {
        return captainAvatar;
    }

    public void setCaptainAvatar(String captainAvatar) {
        this.captainAvatar = captainAvatar;
    }

    public java.util.List<String> getCaptainRoles() {
        return captainRoles;
    }

    public void setCaptainRoles(java.util.List<String> captainRoles) {
        this.captainRoles = captainRoles;
    }

    public String getCompetitionTitle() {
        return competitionTitle;
    }

    public void setCompetitionTitle(String competitionTitle) {
        this.competitionTitle = competitionTitle;
    }

    public Long getCompetitionId() {
        return competitionId;
    }

    public void setCompetitionId(Long competitionId) {
        this.competitionId = competitionId;
    }

    public Boolean getRegistrationClosed() {
        return registrationClosed;
    }

    public void setRegistrationClosed(Boolean registrationClosed) {
        this.registrationClosed = registrationClosed;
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

    public List<TagLiteDto> getRequiredCapabilities() {
        return requiredCapabilities;
    }

    public void setRequiredCapabilities(List<TagLiteDto> requiredCapabilities) {
        this.requiredCapabilities = requiredCapabilities;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }
}
