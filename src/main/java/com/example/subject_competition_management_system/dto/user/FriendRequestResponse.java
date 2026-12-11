package com.example.subject_competition_management_system.dto.user;

import java.time.LocalDateTime;

public class FriendRequestResponse {
    private Long id;
    private UserPublicProfileResponse requester;
    private String message;
    private LocalDateTime createTime;
    private String status;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public UserPublicProfileResponse getRequester() {
        return requester;
    }

    public void setRequester(UserPublicProfileResponse requester) {
        this.requester = requester;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
