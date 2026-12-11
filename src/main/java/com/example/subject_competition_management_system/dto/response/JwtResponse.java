package com.example.subject_competition_management_system.dto.response;

import java.util.List;

public class JwtResponse {
    private String token;
    private String type = "Bearer";
    private String uid;
    private String name;
    private String email;
    private String nickname;
    private String avatar;
    private List<String> roles;

    public JwtResponse(String accessToken, String uid, String email, String nickname, String avatar, List<String> roles) {
        this.token = accessToken;
        this.uid = uid;
        this.email = email;
        this.name = nickname;
        this.nickname = nickname;
        this.avatar = avatar;
        this.roles = roles;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getUid() {
        return uid;
    }

    public void setUid(String uid) {
        this.uid = uid;
    }

    public String getName() {
        return name != null ? name : nickname;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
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

    public List<String> getRoles() {
        return roles;
    }

    public void setRoles(List<String> roles) {
        this.roles = roles;
    }
}
