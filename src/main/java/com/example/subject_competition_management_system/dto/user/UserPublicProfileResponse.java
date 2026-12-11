package com.example.subject_competition_management_system.dto.user;

import com.example.subject_competition_management_system.dto.tag.UserTagProfileDto;

import java.util.List;

public class UserPublicProfileResponse {
    private String uid;
    private String name;
    private String nickname;
    private String avatar;
    private String email;
    private List<String> roles;
    private String realName;
    private String introduction;
    private String college;
    private String major;
    private String title;
    private String grade;
    private List<String> skillTags;
    private java.util.Map<String, Integer> skillLevels;
    private java.util.Map<String, Integer> skillXP;
    private java.util.Map<String, Integer> endorsements;
    private java.util.Set<String> verifiedTags;
    private List<String> expertTags;
    private List<String> awardsHistory;
    private List<String> recommendedTags;
    private boolean isFriend;
    private String friendshipStatus; // NONE, PENDING, ACCEPTED, REJECTED, SENT
    private java.time.LocalDateTime lastLoginTime;
    private Double matchScore;
    private String matchReason;
    private UserTagProfileDto tagProfile;

    public String getUid() {
        return uid;
    }

    public void setUid(String uid) {
        this.uid = uid;
    }

    public String getName() {
        if (name != null && !name.isBlank()) {
            return name;
        }
        if (nickname != null && !nickname.isBlank()) {
            return nickname;
        }
        return realName;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
        if (this.name == null || this.name.isBlank()) {
            this.name = nickname;
        }
    }

    public String getAvatar() {
        return avatar;
    }

    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public List<String> getRoles() {
        return roles;
    }

    public void setRoles(List<String> roles) {
        this.roles = roles;
    }

    public String getRealName() {
        return realName;
    }

    public void setRealName(String realName) {
        this.realName = realName;
    }

    public String getIntroduction() {
        return introduction;
    }

    public void setIntroduction(String introduction) {
        this.introduction = introduction;
    }

    public String getCollege() {
        return college;
    }

    public void setCollege(String college) {
        this.college = college;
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

    public String getGrade() {
        return grade;
    }

    public void setGrade(String grade) {
        this.grade = grade;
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

    public java.util.Map<String, Integer> getSkillXP() {
        return skillXP;
    }

    public void setSkillXP(java.util.Map<String, Integer> skillXP) {
        this.skillXP = skillXP;
    }

    public java.util.Map<String, Integer> getEndorsements() {
        return endorsements;
    }

    public void setEndorsements(java.util.Map<String, Integer> endorsements) {
        this.endorsements = endorsements;
    }

    public java.util.Set<String> getVerifiedTags() {
        return verifiedTags;
    }

    public void setVerifiedTags(java.util.Set<String> verifiedTags) {
        this.verifiedTags = verifiedTags;
    }

    public List<String> getExpertTags() {
        return expertTags;
    }

    public void setExpertTags(List<String> expertTags) {
        this.expertTags = expertTags;
    }

    public List<String> getAwardsHistory() {
        return awardsHistory;
    }

    public void setAwardsHistory(List<String> awardsHistory) {
        this.awardsHistory = awardsHistory;
    }

    public List<String> getRecommendedTags() {
        return recommendedTags;
    }

    public void setRecommendedTags(List<String> recommendedTags) {
        this.recommendedTags = recommendedTags;
    }

    public boolean isFriend() {
        return isFriend;
    }

    public void setFriend(boolean friend) {
        isFriend = friend;
    }

    public String getFriendshipStatus() {
        return friendshipStatus;
    }

    public void setFriendshipStatus(String friendshipStatus) {
        this.friendshipStatus = friendshipStatus;
    }

    public java.time.LocalDateTime getLastLoginTime() {
        return lastLoginTime;
    }

    public void setLastLoginTime(java.time.LocalDateTime lastLoginTime) {
        this.lastLoginTime = lastLoginTime;
    }

    public Double getMatchScore() {
        return matchScore;
    }

    public void setMatchScore(Double matchScore) {
        this.matchScore = matchScore;
    }

    public String getMatchReason() {
        return matchReason;
    }

    public void setMatchReason(String matchReason) {
        this.matchReason = matchReason;
    }

    public UserTagProfileDto getTagProfile() {
        return tagProfile;
    }

    public void setTagProfile(UserTagProfileDto tagProfile) {
        this.tagProfile = tagProfile;
    }
}
