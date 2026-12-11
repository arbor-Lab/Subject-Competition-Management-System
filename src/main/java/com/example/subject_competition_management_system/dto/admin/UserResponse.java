package com.example.subject_competition_management_system.dto.admin;

import com.example.subject_competition_management_system.dto.tag.TagLiteDto;

import java.time.LocalDateTime;
import java.util.Set;

public class UserResponse {
    private String uid;
    private String email;
    private String phone;
    private String nickname;
    private String avatar;
    private LocalDateTime lastLoginTime;
    private Integer status;
    private Set<String> roles;
    private LocalDateTime createTime;

    // Profile fields
    private String realName;
    private String major;
    private String title;
    private Long departmentId;
    private String departmentName;
    private java.util.List<String> skillTags;
    private java.util.Map<String, Integer> skillLevels;
    private java.util.Set<String> verifiedTags;
    private java.util.List<java.util.Map<String, Object>> expertTags;
    private java.util.List<TagLiteDto> selectedCapabilities;
    private java.util.List<TagLiteDto> reviewDomains;

    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }

    public String getAvatar() { return avatar; }
    public void setAvatar(String avatar) { this.avatar = avatar; }

    public LocalDateTime getLastLoginTime() { return lastLoginTime; }
    public void setLastLoginTime(LocalDateTime lastLoginTime) { this.lastLoginTime = lastLoginTime; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public Set<String> getRoles() { return roles; }
    public void setRoles(Set<String> roles) { this.roles = roles; }
    
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public String getRealName() { return realName; }
    public void setRealName(String realName) { this.realName = realName; }

    public String getMajor() { return major; }
    public void setMajor(String major) { this.major = major; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }

    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }

    public java.util.List<String> getSkillTags() { return skillTags; }
    public void setSkillTags(java.util.List<String> skillTags) { this.skillTags = skillTags; }

    public java.util.Map<String, Integer> getSkillLevels() { return skillLevels; }
    public void setSkillLevels(java.util.Map<String, Integer> skillLevels) { this.skillLevels = skillLevels; }

    public java.util.Set<String> getVerifiedTags() { return verifiedTags; }
    public void setVerifiedTags(java.util.Set<String> verifiedTags) { this.verifiedTags = verifiedTags; }

    public java.util.List<java.util.Map<String, Object>> getExpertTags() { return expertTags; }
    public void setExpertTags(java.util.List<java.util.Map<String, Object>> expertTags) { this.expertTags = expertTags; }

    public java.util.List<TagLiteDto> getSelectedCapabilities() { return selectedCapabilities; }
    public void setSelectedCapabilities(java.util.List<TagLiteDto> selectedCapabilities) { this.selectedCapabilities = selectedCapabilities; }

    public java.util.List<TagLiteDto> getReviewDomains() { return reviewDomains; }
    public void setReviewDomains(java.util.List<TagLiteDto> reviewDomains) { this.reviewDomains = reviewDomains; }
}
