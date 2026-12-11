package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.config.SystemAssistantInitializer;
import com.example.subject_competition_management_system.dto.ai.AiChatResponse;
import com.example.subject_competition_management_system.dto.notification.NotificationResponse;
import com.example.subject_competition_management_system.dto.chat.ChatMessageResponse;
import com.example.subject_competition_management_system.entity.ChatMessage;
import com.example.subject_competition_management_system.entity.Notification;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.entity.Work;
import com.example.subject_competition_management_system.repository.ChatMessageRepository;
import com.example.subject_competition_management_system.repository.NotificationRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.repository.WorkRepository;
import com.example.subject_competition_management_system.utils.UserNameUtils;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class NotificationService {

    @org.springframework.beans.factory.annotation.Value("${app.notifications.retention-days:30}")
    private long retentionDays;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private WorkRepository workRepository;

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Transactional
    public void sendNotification(String userId, String type, String title, String content) {
        sendNotification(userId, type, title, content, null);
    }

    @Transactional
    public void sendNotification(String userId, String type, String title, String content, Long targetId) {
        User user = userRepository.findByUid(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        Notification notification = new Notification();
        notification.setUser(user);
        notification.setType(type);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setTargetId(targetId);
        notification.setRead(false);

        notification = notificationRepository.save(notification);

        // 推送 WebSocket 消息
        pushNotification(userId, notification);
        mirrorAssistantNoticeIfNeeded(userId, notification);
    }

    private void pushNotification(String userId, Notification notification) {
        NotificationResponse response = new NotificationResponse();
        response.setId(notification.getId());
        response.setType(notification.getType());
        response.setTitle(notification.getTitle());
        response.setContent(notification.getContent());
        response.setTargetId(notification.getTargetId());
        response.setRead(notification.isRead());
        response.setCreateTime(notification.getCreateTime());

        messagingTemplate.convertAndSendToUser(
                Objects.requireNonNull(userId),
                "/queue/notifications",
                response);
    }

    private void mirrorAssistantNoticeIfNeeded(String userId, Notification notification) {
        if (notification == null || SystemAssistantInitializer.ASSISTANT_UID.equals(userId)) {
            return;
        }

        AssistantAction action = resolveAssistantAction(notification.getType(), notification.getTargetId());
        if (action == null) {
            return;
        }

        userRepository.findByUid(SystemAssistantInitializer.ASSISTANT_UID).ifPresent(assistant -> {
            AiChatResponse payload = new AiChatResponse();
            payload.setReply(notification.getContent());
            payload.setWarning(notification.getTitle());
            payload.setAssistantUid(assistant.getUid());
            payload.setActionOnly(true);
            payload.setActionLabel(action.label);
            payload.setActionPath(action.path);
            payload.setActionQuery(action.query);

            ChatMessage message = new ChatMessage();
            message.setSender(assistant);
            message.setReceiver(notification.getUser());
            message.setContent(notification.getContent());
            message.setAiPayload(serializeAssistantPayload(payload));
            message.setCreateTime(LocalDateTime.now());

            ChatMessage saved = chatMessageRepository.save(message);
            pushAssistantNotice(saved, payload, assistant);
        });
    }

    private void pushAssistantNotice(ChatMessage message, AiChatResponse payload, User assistant) {
        ChatMessageResponse response = new ChatMessageResponse();
        response.setId(message.getId());
        response.setContent(message.getContent());
        response.setCreateTime(message.getCreateTime());
        response.setRead(message.isRead());
        response.setRecalled(message.isRecalled());
        response.setAiPayload(payload);
        if (message.getReceiver() != null) {
            response.setReceiverId(message.getReceiver().getUid());
        }

        ChatMessageResponse.SenderInfo senderInfo = new ChatMessageResponse.SenderInfo();
        senderInfo.setUid(assistant.getUid());
        senderInfo.setNickname(UserNameUtils.resolveDisplayName(assistant));
        senderInfo.setAvatar(assistant.getAvatar());
        senderInfo.setRoles(assistant.getRoles().stream()
                .map(role -> role.getRoleCode())
                .toList());
        response.setSender(senderInfo);

        messagingTemplate.convertAndSendToUser(
                Objects.requireNonNull(message.getReceiver().getUid()),
                "/queue/chat",
                response);
    }

    private String serializeAssistantPayload(AiChatResponse payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            throw new RuntimeException("助手提醒消息序列化失败", ex);
        }
    }

    private AssistantAction resolveAssistantAction(String type, Long targetId) {
        if (type == null) {
            return null;
        }

        if (("TEAM_APPLICATION".equals(type) || "TEAM".equals(type) || "TEAM_REMINDER".equals(type)) && targetId != null) {
            return new AssistantAction("查看队伍", "/team/manage", Map.of("teamId", String.valueOf(targetId)));
        }

        if ("COMPETITION_START".equals(type) && targetId != null) {
            return new AssistantAction("查看竞赛", "/competition/" + targetId, Collections.emptyMap());
        }

        if ("APPEAL_ASSIGNMENT".equals(type)) {
            return new AssistantAction("前往仲裁", "/teacher/arbitration", Collections.emptyMap());
        }

        if ("APPEAL_REMIND".equals(type) && targetId != null) {
            return workRepository.findById(targetId)
                    .map(this::buildAppealReminderAction)
                    .orElse(null);
        }

        return null;
    }

    private AssistantAction buildAppealReminderAction(Work work) {
        Map<String, String> query = new HashMap<>();
        query.put("openAppealWorkId", String.valueOf(work.getId()));
        return new AssistantAction(
                "前往申诉",
                "/competition/" + work.getTeam().getCompetition().getId(),
                query);
    }

    private static final class AssistantAction {
        private final String label;
        private final String path;
        private final Map<String, String> query;

        private AssistantAction(String label, String path, Map<String, String> query) {
            this.label = label;
            this.path = path;
            this.query = query;
        }
    }

    public List<Notification> getUserNotifications(String userId) {
        return notificationRepository.findByUserUidAndIsDeletedFalseOrderByCreateTimeDesc(userId);
    }

    public long getUnreadCount(String userId) {
        return notificationRepository.countByUserUidAndIsReadFalseAndIsDeletedFalse(userId);
    }

    @Transactional
    public void deleteNotification(Long notificationId, String userId) {
        Notification notification = notificationRepository.findById(Objects.requireNonNull(notificationId))
                .orElseThrow(() -> new RuntimeException("通知不存在"));
        if (!notification.getUser().getUid().equals(userId)) {
            throw new RuntimeException("无权操作");
        }
        notification.setDeleted(true);
        notificationRepository.save(notification);
    }

    @Transactional
    public void deleteNotifications(List<Long> notificationIds, String userId) {
        if (notificationIds == null || notificationIds.isEmpty()) return;
        List<Notification> notifications = notificationRepository.findAllById(notificationIds);
        for (Notification n : notifications) {
            if (n.getUser().getUid().equals(userId)) {
                n.setDeleted(true);
            }
        }
        if (notifications != null && !notifications.isEmpty()) {
            notificationRepository.saveAll(notifications);
        }
    }

    @Scheduled(cron = "${app.notifications.cleanup-cron:0 0 2 * * *}")
    @Transactional
    public void cleanUpOldNotifications() {
        LocalDateTime threshold = LocalDateTime.now().minusDays(retentionDays);
        List<Notification> oldNotifications = notificationRepository.findByCreateTimeBefore(threshold);
        if (oldNotifications.isEmpty()) {
            return;
        }
        notificationRepository.deleteAll(oldNotifications);
    }

    @Transactional
    public void markAsRead(Long notificationId, String userId) {
        Notification notification = notificationRepository.findById(Objects.requireNonNull(notificationId))
                .orElseThrow(() -> new RuntimeException("通知不存在"));

        if (!notification.getUser().getUid().equals(userId)) {
            throw new RuntimeException("无权访问该通知");
        }

        notification.setRead(true);
        notificationRepository.save(notification);
    }

    @Transactional
    public void markAllAsRead(String userId) {
        List<Notification> notifications = notificationRepository
                .findByUserUidAndIsDeletedFalseOrderByCreateTimeDesc(userId);
        for (Notification n : notifications) {
            if (!n.isRead()) {
                n.setRead(true);
            }
        }
        notificationRepository.saveAll(Objects.requireNonNull(notifications));
    }
}
