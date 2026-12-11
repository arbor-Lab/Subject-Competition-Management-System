package com.example.subject_competition_management_system.entity;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "user_expert_tags")
public class UserExpertTag {

    @EmbeddedId
    private UserExpertTagId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("userId")
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("tagId")
    @JoinColumn(name = "tag_id")
    private ExpertTag expertTag;

    @Column(columnDefinition = "int default 1")
    private Integer level = 1;

    @Column(columnDefinition = "int default 0")
    private Integer xp = 0;

    @Column(name = "last_earned_time")
    private LocalDateTime lastEarnedTime;

    @PrePersist
    @PreUpdate
    protected void onUpdate() {
        lastEarnedTime = LocalDateTime.now();
    }

    public UserExpertTagId getId() {
        return id;
    }

    public void setId(UserExpertTagId id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public ExpertTag getExpertTag() {
        return expertTag;
    }

    public void setExpertTag(ExpertTag expertTag) {
        this.expertTag = expertTag;
    }

    public Integer getLevel() {
        return level;
    }

    public void setLevel(Integer level) {
        this.level = level;
    }

    public Integer getXp() {
        return xp;
    }

    public void setXp(Integer xp) {
        this.xp = xp;
    }

    public LocalDateTime getLastEarnedTime() {
        return lastEarnedTime;
    }

    public void setLastEarnedTime(LocalDateTime lastEarnedTime) {
        this.lastEarnedTime = lastEarnedTime;
    }

    @Embeddable
    public static class UserExpertTagId implements Serializable {
        @Column(name = "user_id", length = 10)
        private String userId;

        @Column(name = "tag_id")
        private Long tagId;

        public UserExpertTagId() {}

        public UserExpertTagId(String userId, Long tagId) {
            this.userId = userId;
            this.tagId = tagId;
        }

        public String getUserId() { return userId; }
        public void setUserId(String userId) { this.userId = userId; }
        public Long getTagId() { return tagId; }
        public void setTagId(Long tagId) { this.tagId = tagId; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            UserExpertTagId that = (UserExpertTagId) o;
            return Objects.equals(userId, that.userId) && Objects.equals(tagId, that.tagId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(userId, tagId);
        }
    }
}
