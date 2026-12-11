package com.example.subject_competition_management_system.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Entity
@Table(name = "user_profiles")
public class UserProfile {

    @Id
    @Column(name = "user_id", length = 10)
    private String userId;

    @OneToOne
    @MapsId
    @JoinColumn(name = "user_id", columnDefinition = "VARCHAR(10)")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    private String realName;
    private String major;
    private String grade;
    private String title; // For teachers

    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "user_id", insertable = false, updatable = false)
    private Set<UserExpertTag> userExpertTags = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "user_id", insertable = false, updatable = false)
    private Set<UserAward> awards = new HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "user_review_domains",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "domain_id")
    )
    private Set<Tag> reviewDomains = new HashSet<>();

    @Lob
    private String introduction;

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Department getDepartment() {
        return department;
    }

    public void setDepartment(Department department) {
        this.department = department;
    }

    public String getCollege() {
        return department != null ? department.getCollege() : null;
    }

    public String getRealName() {
        return realName;
    }

    public void setRealName(String realName) {
        this.realName = realName;
    }

    public String getMajor() {
        return major;
    }

    public void setMajor(String major) {
        this.major = major;
    }

    public String getGrade() {
        return grade;
    }

    public void setGrade(String grade) {
        this.grade = grade;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public Set<UserExpertTag> getUserExpertTags() {
        return userExpertTags;
    }

    public void setUserExpertTags(Set<UserExpertTag> userExpertTags) {
        this.userExpertTags = userExpertTags;
    }

    public Set<UserAward> getAwards() {
        return awards;
    }

    public void setAwards(Set<UserAward> awards) {
        this.awards = awards;
    }

    public Set<Tag> getReviewDomains() {
        return reviewDomains;
    }

    public void setReviewDomains(Set<Tag> reviewDomains) {
        this.reviewDomains = reviewDomains;
    }

    public String getIntroduction() {
        return introduction;
    }

    public void setIntroduction(String introduction) {
        this.introduction = introduction;
    }
}
