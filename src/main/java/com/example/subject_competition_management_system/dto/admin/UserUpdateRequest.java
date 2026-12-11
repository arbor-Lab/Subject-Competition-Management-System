package com.example.subject_competition_management_system.dto.admin;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import java.util.Set;

public class UserUpdateRequest {
    @Email(message = "邮箱格式不正确")
    private String email;

    private String phone;
    
    @Pattern(regexp = "^([\\u4e00-\\u9fa5]+|[a-zA-Z]+)$", message = "昵称必须为纯中文或纯英文")
    private String nickname;
    private Set<String> roles;
    private Integer status; // 1: Active, 0: Disabled

    // Profile fields
    private String realName;
    private String major;
    private String title;
    private Long departmentId;
    private Set<Long> expertTagIds;
    private Set<Long> selectedCapabilityIds;
    private Set<Long> reviewDomainIds;

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }

    public Set<String> getRoles() { return roles; }
    public void setRoles(Set<String> roles) { this.roles = roles; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public String getRealName() { return realName; }
    public void setRealName(String realName) { this.realName = realName; }

    public String getMajor() { return major; }
    public void setMajor(String major) { this.major = major; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }

    public Set<Long> getExpertTagIds() { return expertTagIds; }
    public void setExpertTagIds(Set<Long> expertTagIds) { this.expertTagIds = expertTagIds; }

    public Set<Long> getSelectedCapabilityIds() { return selectedCapabilityIds; }
    public void setSelectedCapabilityIds(Set<Long> selectedCapabilityIds) { this.selectedCapabilityIds = selectedCapabilityIds; }

    public Set<Long> getReviewDomainIds() { return reviewDomainIds; }
    public void setReviewDomainIds(Set<Long> reviewDomainIds) { this.reviewDomainIds = reviewDomainIds; }
}
