package com.example.subject_competition_management_system.dto.admin;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Set;

public class UserCreateRequest {
    @NotBlank(message = "用户UID不能为空")
    @Pattern(regexp = "^[0-9]{10}$", message = "用户UID必须为10位数字ID")
    private String uid;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 40, message = "密码长度必须在6-40之间")
    private String password;

    @Email(message = "邮箱格式不正确")
    private String email;

    private String phone;
    
    @Pattern(regexp = "^([\\u4e00-\\u9fa5]+|[a-zA-Z]+)$", message = "昵称必须为纯中文或纯英文")
    private String nickname;
    private Set<String> roles;

    // Profile fields
    private String realName;
    private String college;
    private String major;
    private String title;
    private String studentId;
    private Long departmentId;
    private Set<Long> expertTagIds;
    private Set<Long> selectedCapabilityIds;
    private Set<Long> reviewDomainIds;

    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }

    public Set<String> getRoles() { return roles; }
    public void setRoles(Set<String> roles) { this.roles = roles; }

    public String getRealName() { return realName; }
    public void setRealName(String realName) { this.realName = realName; }

    public String getCollege() { return college; }
    public void setCollege(String college) { this.college = college; }

    public String getMajor() { return major; }
    public void setMajor(String major) { this.major = major; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }

    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }

    public Set<Long> getExpertTagIds() { return expertTagIds; }
    public void setExpertTagIds(Set<Long> expertTagIds) { this.expertTagIds = expertTagIds; }

    public Set<Long> getSelectedCapabilityIds() { return selectedCapabilityIds; }
    public void setSelectedCapabilityIds(Set<Long> selectedCapabilityIds) { this.selectedCapabilityIds = selectedCapabilityIds; }

    public Set<Long> getReviewDomainIds() { return reviewDomainIds; }
    public void setReviewDomainIds(Set<Long> reviewDomainIds) { this.reviewDomainIds = reviewDomainIds; }
}
