package com.example.subject_competition_management_system.dto.chat;

import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public class ChatContactDto {
    private String uid;
    private String nickname;
    private String avatar;
    private List<String> roles;
    private String lastMessage;
    private LocalDateTime lastMessageTime;
    private int unreadCount;
    private LocalDateTime lastLoginTime;
    private String type; // USER, GROUP
    private String creatorId;
    private Long teamId; // If associated with a team
    private String regStartReminders;
    private String regEndReminders;
    private String compStartReminders;
    private String compEndReminders;

    @JsonProperty("isTop")
    private boolean isTop;
    
    @JsonProperty("isMuted")
    private boolean isMuted;
    
    @JsonProperty("isBlocked")
    private boolean isBlocked;

    public String getUid() {
        return uid;
    }

    public void setUid(String uid) {
        this.uid = uid;
    }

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

    public List<String> getRoles() {
        return roles;
    }

    public void setRoles(List<String> roles) {
        this.roles = roles;
    }

    public String getLastMessage() {
        return lastMessage;
    }

    public void setLastMessage(String lastMessage) {
        this.lastMessage = lastMessage;
    }

    public LocalDateTime getLastMessageTime() {
        return lastMessageTime;
    }

    public void setLastMessageTime(LocalDateTime lastMessageTime) {
        this.lastMessageTime = lastMessageTime;
    }

    public int getUnreadCount() {
        return unreadCount;
    }

    public void setUnreadCount(int unreadCount) {
        this.unreadCount = unreadCount;
    }

    public LocalDateTime getLastLoginTime() {
        return lastLoginTime;
    }

    public void setLastLoginTime(LocalDateTime lastLoginTime) {
        this.lastLoginTime = lastLoginTime;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getCreatorId() {
        return creatorId;
    }

    public void setCreatorId(String creatorId) {
        this.creatorId = creatorId;
    }

    public Long getTeamId() {
        return teamId;
    }

    public void setTeamId(Long teamId) {
        this.teamId = teamId;
    }

    public String getRegStartReminders() {
        return regStartReminders;
    }

    public void setRegStartReminders(String regStartReminders) {
        this.regStartReminders = regStartReminders;
    }

    public String getRegEndReminders() {
        return regEndReminders;
    }

    public void setRegEndReminders(String regEndReminders) {
        this.regEndReminders = regEndReminders;
    }

    public String getCompStartReminders() {
        return compStartReminders;
    }

    public void setCompStartReminders(String compStartReminders) {
        this.compStartReminders = compStartReminders;
    }

    public String getCompEndReminders() {
        return compEndReminders;
    }

    public void setCompEndReminders(String compEndReminders) {
        this.compEndReminders = compEndReminders;
    }

    public boolean isTop() {
        return isTop;
    }

    public void setTop(boolean top) {
        isTop = top;
    }

    public boolean isMuted() {
        return isMuted;
    }

    public void setMuted(boolean muted) {
        isMuted = muted;
    }

    public boolean isBlocked() {
        return isBlocked;
    }

    public void setBlocked(boolean blocked) {
        isBlocked = blocked;
    }
}
