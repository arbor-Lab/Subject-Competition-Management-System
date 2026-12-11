package com.example.subject_competition_management_system.dto.user;

import com.example.subject_competition_management_system.dto.tag.UserTagProfileDto;

import java.util.List;
import java.util.Map;
import java.util.Set;

public class UserProfileResponse {
    private String uid;
    private String email;
    private String name;
    private String nickname;
    private String realName;
    private String avatar;
    private String phone;
    private Set<String> roles;
    
    // New fields
    private String introduction;
    private String college;
    private String major;
    private String title;
    private List<String> skillTags;
    private Map<String, Integer> skillLevels;
    private Map<String, Integer> skillXP;
    private Map<String, Integer> endorsements;
    private Set<String> verifiedTags;
    private List<String> awardsHistory;
    private List<String> recommendedTags;
    private UserTagProfileDto tagProfile;

    public UserProfileResponse() {
    }

    public UserProfileResponse(String uid, String email, String nickname, String realName, String avatar, String phone, Set<String> roles) {
        this.uid = uid;
        this.email = email;
        this.name = nickname;
        this.nickname = nickname;
        this.realName = realName;
        this.avatar = avatar;
        this.phone = phone;
        this.roles = roles;
    }

    // Constructor with new fields
    public UserProfileResponse(String uid, String email, String nickname, String realName, String avatar, String phone, Set<String> roles, String introduction, String college, String major, String title, List<String> skillTags, List<String> awardsHistory) {
        this(uid, email, nickname, realName, avatar, phone, roles);
        this.introduction = introduction;
        this.college = college;
        this.major = major;
        this.title = title;
        this.skillTags = skillTags;
        this.awardsHistory = awardsHistory;
    }

    // Constructor with all fields
    public UserProfileResponse(String uid, String email, String nickname, String realName, String avatar, String phone, Set<String> roles, String introduction, String college, String major, String title, List<String> skillTags, Map<String, Integer> skillLevels, Set<String> verifiedTags, List<String> awardsHistory) {
        this(uid, email, nickname, realName, avatar, phone, roles, introduction, college, major, title, skillTags, awardsHistory);
        this.skillLevels = skillLevels;
        this.verifiedTags = verifiedTags;
    }

    public String getUid() {
        return uid;
    }

    public void setUid(String uid) {
        this.uid = uid;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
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

    public String getRealName() {
        return realName;
    }

    public void setRealName(String realName) {
        this.realName = realName;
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

    public Set<String> getRoles() {
        return roles;
    }

    public void setRoles(Set<String> roles) {
        this.roles = roles;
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

    public List<String> getSkillTags() {
        return skillTags;
    }

    public void setSkillTags(List<String> skillTags) {
        this.skillTags = skillTags;
    }

    public Map<String, Integer> getSkillLevels() {
        return skillLevels;
    }

    public void setSkillLevels(Map<String, Integer> skillLevels) {
        this.skillLevels = skillLevels;
    }

    public Map<String, Integer> getSkillXP() {
        return skillXP;
    }

    public void setSkillXP(Map<String, Integer> skillXP) {
        this.skillXP = skillXP;
    }

    public Map<String, Integer> getEndorsements() {
        return endorsements;
    }

    public void setEndorsements(Map<String, Integer> endorsements) {
        this.endorsements = endorsements;
    }

    public Set<String> getVerifiedTags() {
        return verifiedTags;
    }

    public void setVerifiedTags(Set<String> verifiedTags) {
        this.verifiedTags = verifiedTags;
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

    public UserTagProfileDto getTagProfile() {
        return tagProfile;
    }

    public void setTagProfile(UserTagProfileDto tagProfile) {
        this.tagProfile = tagProfile;
    }
}
