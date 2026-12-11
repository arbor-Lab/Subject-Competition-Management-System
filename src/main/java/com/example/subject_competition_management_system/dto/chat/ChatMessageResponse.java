package com.example.subject_competition_management_system.dto.chat;

import com.example.subject_competition_management_system.dto.ai.AiChatResponse;

import java.time.LocalDateTime;
import java.util.List;

public class ChatMessageResponse {
    private Long id;
    private SenderInfo sender;
    private String receiverId;
    private Long groupId;
    private String content;
    private LocalDateTime createTime;
    private boolean isRead;
    private boolean isRecalled;
    private AiChatResponse aiPayload;
    private ChatMessageResponse replyTo;

    public static class SenderInfo {
        private String uid;
        private String nickname;
        private String avatar;
        private List<String> roles;
        private LocalDateTime lastLoginTime;

        public String getUid() { return uid; }
        public void setUid(String uid) { this.uid = uid; }
        public String getNickname() { return nickname; }
        public void setNickname(String nickname) { this.nickname = nickname; }
        public String getAvatar() { return avatar; }
        public void setAvatar(String avatar) { this.avatar = avatar; }
        public List<String> getRoles() { return roles; }
        public void setRoles(List<String> roles) { this.roles = roles; }
        public LocalDateTime getLastLoginTime() { return lastLoginTime; }
        public void setLastLoginTime(LocalDateTime lastLoginTime) { this.lastLoginTime = lastLoginTime; }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public SenderInfo getSender() { return sender; }
    public void setSender(SenderInfo sender) { this.sender = sender; }
    public String getReceiverId() { return receiverId; }
    public void setReceiverId(String receiverId) { this.receiverId = receiverId; }
    public Long getGroupId() { return groupId; }
    public void setGroupId(Long groupId) { this.groupId = groupId; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public boolean isRead() { return isRead; }
    public void setRead(boolean read) { isRead = read; }
    public boolean isRecalled() { return isRecalled; }
    public void setRecalled(boolean recalled) { isRecalled = recalled; }
    public AiChatResponse getAiPayload() { return aiPayload; }
    public void setAiPayload(AiChatResponse aiPayload) { this.aiPayload = aiPayload; }
    public ChatMessageResponse getReplyTo() { return replyTo; }
    public void setReplyTo(ChatMessageResponse replyTo) { this.replyTo = replyTo; }
}
