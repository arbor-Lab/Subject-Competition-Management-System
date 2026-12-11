package com.example.subject_competition_management_system.dto.user;

import java.util.List;

public class UpdateProfileRequest {
    private String nickname;
    private String avatar;
    private String phone;
    private String email;
    private String introduction;
    private Long departmentId;
    private String major;
    private String title;
    private List<String> skillTags;
    private java.util.Map<String, Integer> skillLevels;
    private List<String> awardsHistory;

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getAvatar() {
        return avatar;
    }

    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getIntroduction() {
        return introduction;
    }

    public void setIntroduction(String introduction) {
        this.introduction = introduction;
    }

    public Long getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(Long departmentId) {
        this.departmentId = departmentId;
    }

    public String getMajor() {
        return major;
    }

    public void setMajor(String major) {
        this.major = major;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public List<String> getSkillTags() {
        return skillTags;
    }

    public void setSkillTags(List<String> skillTags) {
        this.skillTags = skillTags;
    }

    public java.util.Map<String, Integer> getSkillLevels() {
        return skillLevels;
    }

    public void setSkillLevels(java.util.Map<String, Integer> skillLevels) {
        this.skillLevels = skillLevels;
    }

    public List<String> getAwardsHistory() {
        return awardsHistory;
    }

    public void setAwardsHistory(List<String> awardsHistory) {
        this.awardsHistory = awardsHistory;
    }
}
