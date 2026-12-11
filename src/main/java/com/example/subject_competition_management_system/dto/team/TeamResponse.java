package com.example.subject_competition_management_system.dto.team;

import java.time.LocalDateTime;
import java.util.List;

public class TeamResponse {
    private Long id;
    private String name;
    private String slogan;
    private String status;
    private Long competitionId;
    private String competitionTitle;
    private LocalDateTime regStartTime;
    private LocalDateTime regEndTime;
    private String captainUid;
    private String captainName;
    private String captainAvatar;
    private java.util.List<String> captainRoles;
    private Integer maxParticipants;
    private Boolean isRecruiting;
    private String award;
    private Double score;
    private String workTitle;
    private String workStatus;
    private List<TeamMemberResponse> members;
    private Long chatGroupId; // To indicate if a group chat exists

    public String getCaptainUid() {
        return captainUid;
    }

    public void setCaptainUid(String captainUid) {
        this.captainUid = captainUid;
    }

    public String getWorkStatus() {
        return workStatus;
    }

    public void setWorkStatus(String workStatus) {
        this.workStatus = workStatus;
    }

    public String getAward() {
        return award;
    }

    public void setAward(String award) {
        this.award = award;
    }

    public Double getScore() {
        return score;
    }

    public void setScore(Double score) {
        this.score = score;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSlogan() {
        return slogan;
    }

    public void setSlogan(String slogan) {
        this.slogan = slogan;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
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

    public LocalDateTime getRegStartTime() {
        return regStartTime;
    }

    public void setRegStartTime(LocalDateTime regStartTime) {
        this.regStartTime = regStartTime;
    }

    public LocalDateTime getRegEndTime() {
        return regEndTime;
    }

    public void setRegEndTime(LocalDateTime regEndTime) {
        this.regEndTime = regEndTime;
    }

    public String getWorkTitle() {
        return workTitle;
    }

    public void setWorkTitle(String workTitle) {
        this.workTitle = workTitle;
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

    public Integer getMaxParticipants() {
        return maxParticipants;
    }

    public void setMaxParticipants(Integer maxParticipants) {
        this.maxParticipants = maxParticipants;
    }

    public Boolean getIsRecruiting() {
        return isRecruiting;
    }

    public void setIsRecruiting(Boolean isRecruiting) {
        this.isRecruiting = isRecruiting;
    }

    public List<TeamMemberResponse> getMembers() {
        return members;
    }

    public void setMembers(List<TeamMemberResponse> members) {
        this.members = members;
    }

    public Long getChatGroupId() {
        return chatGroupId;
    }

    public void setChatGroupId(Long chatGroupId) {
        this.chatGroupId = chatGroupId;
    }
}
