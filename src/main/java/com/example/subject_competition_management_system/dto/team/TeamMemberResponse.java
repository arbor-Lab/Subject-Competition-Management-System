package com.example.subject_competition_management_system.dto.team;

import com.example.subject_competition_management_system.dto.tag.TagLiteDto;
import com.example.subject_competition_management_system.dto.tag.UserTagProfileDto;

public class TeamMemberResponse {
    private String uid;
    private String nickname;
    private String avatar;
    private String email;
    private String role;
    private java.util.List<String> roles;
    private java.util.List<TagLiteDto> selectedCapabilities;
    private UserTagProfileDto tagProfile;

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

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public java.util.List<String> getRoles() {
        return roles;
    }

    public void setRoles(java.util.List<String> roles) {
        this.roles = roles;
    }

    public java.util.List<TagLiteDto> getSelectedCapabilities() {
        return selectedCapabilities;
    }

    public void setSelectedCapabilities(java.util.List<TagLiteDto> selectedCapabilities) {
        this.selectedCapabilities = selectedCapabilities;
    }

    public UserTagProfileDto getTagProfile() {
        return tagProfile;
    }

    public void setTagProfile(UserTagProfileDto tagProfile) {
        this.tagProfile = tagProfile;
    }
}
