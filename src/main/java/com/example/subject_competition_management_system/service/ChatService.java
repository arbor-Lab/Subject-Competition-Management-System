package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.dto.ai.AiChatResponse;
import com.example.subject_competition_management_system.entity.*;
import com.example.subject_competition_management_system.repository.*;
import com.example.subject_competition_management_system.utils.AvatarUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Optional;

import com.example.subject_competition_management_system.config.SystemAssistantInitializer;
import com.example.subject_competition_management_system.dto.chat.ChatContactDto;
import com.example.subject_competition_management_system.dto.chat.ChatMessageResponse;
import com.example.subject_competition_management_system.utils.UserNameUtils;
import org.springframework.lang.NonNull;
import java.util.Comparator;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;

@Service
public class ChatService {

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FriendshipRepository friendshipRepository;

    @Autowired
    private ChatGroupRepository chatGroupRepository;

    @Autowired
    private ChatGroupMemberRepository chatGroupMemberRepository;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private TeamMemberRepository teamMemberRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Transactional
    public ChatMessage sendMessage(String senderId, String receiverId, Long groupId, String content, Long replyToId) {
        User sender = userRepository.findByUid(senderId)
                .orElseThrow(() -> new RuntimeException("发送者不存在"));

        ChatMessage message = new ChatMessage();
        message.setSender(sender);
        message.setContent(content);

        if (groupId != null) {
            ChatGroup group = chatGroupRepository.findById(Objects.requireNonNull(groupId))
                    .orElseThrow(() -> new RuntimeException("群组不存在"));
            message.setGroup(group);
        } else if (receiverId != null) {
            User receiver = userRepository.findByUid(receiverId)
                    .orElseThrow(() -> new RuntimeException("接收者不存在"));
            message.setReceiver(receiver);
        } else {
            throw new RuntimeException("必须指定接收者或群组");
        }

        if (replyToId != null) {
            chatMessageRepository.findById(Objects.requireNonNull(replyToId)).ifPresent(message::setReplyTo);
        }

        ChatMessage savedMessage = chatMessageRepository.save(message);

        // 推送实时消息
        pushChatMessage(savedMessage);

        return savedMessage;
    }

    public void pushChatMessage(@NonNull ChatMessage message) {
        ChatMessageResponse response = convertToResponse(message);

        if (message.getGroup() != null) {
            // 群聊消息：推送给所有群成员（排除发送者由前端处理或后端过滤）
            List<ChatGroupMember> members = chatGroupMemberRepository.findByGroupId(Objects.requireNonNull(message.getGroup().getId()));
            for (ChatGroupMember member : members) {
                if (!member.getUser().getUid().equals(message.getSender().getUid())) {
                    messagingTemplate.convertAndSendToUser(
                            Objects.requireNonNull(member.getUser().getUid()),
                            "/queue/chat",
                            Objects.requireNonNull(response));
                }
            }
        } else if (message.getReceiver() != null) {
            // 私聊消息：推送给接收者
            messagingTemplate.convertAndSendToUser(
                    Objects.requireNonNull(message.getReceiver().getUid()),
                    "/queue/chat",
                    Objects.requireNonNull(response));
        }
    }

    @Transactional
    public void sendSystemMessage(Long groupId, String content) {
        User systemAssistant = userRepository.findByUid(SystemAssistantInitializer.ASSISTANT_UID)
                .orElseThrow(() -> new RuntimeException("系统助手账号不存在"));
        ChatGroup group = chatGroupRepository.findById(Objects.requireNonNull(groupId))
                .orElseThrow(() -> new RuntimeException("群组不存在"));

        ChatMessage message = new ChatMessage();
        message.setSender(systemAssistant);
        message.setGroup(group);
        message.setContent(content);
        message.setCreateTime(java.time.LocalDateTime.now());

        message = chatMessageRepository.save(message);
        pushChatMessage(message);
    }

    @Transactional
    public void recallMessage(String userId, Long messageId) {
        ChatMessage message = chatMessageRepository.findById(Objects.requireNonNull(messageId))
                .orElseThrow(() -> new RuntimeException("消息不存在"));

        if (!message.getSender().getUid().equals(userId)) {
            throw new RuntimeException("只能撤回自己发送的消息");
        }

        // 钉钉逻辑：通常限制在几分钟内撤回，这里设置2分钟
        if (message.getCreateTime().plusMinutes(2).isBefore(java.time.LocalDateTime.now())) {
            throw new RuntimeException("消息发送已超过2分钟，无法撤回");
        }

        message.setRecalled(true);
        chatMessageRepository.save(message);
    }

    @Transactional(readOnly = true)
    public List<ChatMessageResponse> getChatHistory(String userId, String otherUserId) {
        List<ChatMessage> messages = chatMessageRepository.findChatHistory(userId, otherUserId);
        return messages.stream().map(this::convertToResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ChatMessageResponse> getGroupChatHistory(Long groupId) {
        List<ChatMessage> messages = chatMessageRepository.findGroupChatHistory(Objects.requireNonNull(groupId));
        return messages.stream().map(this::convertToResponse).collect(Collectors.toList());
    }

    public ChatMessageResponse convertToResponse(ChatMessage m) {
        if (m == null)
            return null;

        ChatMessageResponse response = new ChatMessageResponse();
        response.setId(m.getId());
        response.setContent(m.isRecalled() ? "消息已撤回" : m.getContent());
        response.setCreateTime(m.getCreateTime());
        response.setRead(m.isRead());
        response.setRecalled(m.isRecalled());
        if (!m.isRecalled()) {
            response.setAiPayload(parseAiPayload(m.getAiPayload()));
        }
        if (m.getReceiver() != null) {
            response.setReceiverId(m.getReceiver().getUid());
        }
        if (m.getGroup() != null) {
            response.setGroupId(Objects.requireNonNull(m.getGroup().getId()));
        }

        ChatMessageResponse.SenderInfo senderInfo = new ChatMessageResponse.SenderInfo();
        User sender = m.getSender();
        senderInfo.setUid(sender.getUid());
        senderInfo.setNickname(UserNameUtils.resolveDisplayName(sender));
        senderInfo.setAvatar(sender.getAvatar());
        senderInfo.setRoles(sender.getRoles().stream()
                .map(com.example.subject_competition_management_system.entity.Role::getRoleCode)
                .collect(Collectors.toList()));

        response.setSender(senderInfo);

        if (m.getReplyTo() != null && !m.isRecalled()) {
            response.setReplyTo(convertToResponse(m.getReplyTo()));
        }

        return response;
    }

    @Transactional
    public void markAsRead(String userId, String contactId, String type) {
        if ("USER".equals(type)) {
            List<ChatMessage> unread = chatMessageRepository.findUnreadMessages(userId, contactId);
            unread.forEach(m -> m.setRead(true));
            chatMessageRepository.saveAll(unread);
        } else if ("GROUP".equals(type)) {
            ChatGroupMember gm = chatGroupMemberRepository.findByGroupIdAndUserUid(Long.parseLong(contactId), userId)
                    .orElseThrow(() -> new RuntimeException("不是群成员"));
            gm.setLastReadTime(java.time.LocalDateTime.now());
            chatGroupMemberRepository.save(gm);
        }
    }

    @Transactional(readOnly = true)
    public int getTotalUnreadCount(String userId) {
        // 1. Unread private messages
        int privateUnread = chatMessageRepository.countUnreadMessagesForUser(userId);

        // 2. Unread group messages
        int groupUnread = 0;
        List<ChatGroupMember> groupMemberships = chatGroupMemberRepository.findByUserUid(userId);
        for (ChatGroupMember gm : groupMemberships) {
            groupUnread += chatMessageRepository.countUnreadGroupMessages(Objects.requireNonNull(gm.getGroup().getId()), gm.getLastReadTime(),
                    userId);
        }

        return privateUnread + groupUnread;
    }

    @Transactional(readOnly = true)
    public List<ChatContactDto> getChatContacts(String userId) {
        Map<String, ChatContactDto> contactMap = new HashMap<>();

        // 1. Add all users who have exchanged messages with current user
        List<String> messageUserIds = chatMessageRepository.findUserIdsWithMessages(userId);
        for (String otherId : messageUserIds) {
            userRepository.findByUid(otherId).ifPresent(user -> {
                ChatContactDto dto = createChatContactDto(user, userId);
                contactMap.put("USER_" + otherId, dto);
            });
        }

        // 2. Add all official friends and pinned contacts (even if no messages yet)
        List<Friendship> friendships = friendshipRepository.findFriendsOrPinnedByUserId(userId);
        for (Friendship f : friendships) {
            User friend = f.getRequester().getUid().equals(userId) ? f.getAddressee() : f.getRequester();
            String key = "USER_" + friend.getUid();
            if (!contactMap.containsKey(key)) {
                ChatContactDto dto = createChatContactDto(friend, userId);
                contactMap.put(key, dto);
            } else {
                // Update settings if already in map
                ChatContactDto dto = contactMap.get(key);
                boolean isRequester = f.getRequester().getUid().equals(userId);
                dto.setTop(isRequester ? f.isRequesterTop() : f.isAddresseeTop());
                dto.setMuted(isRequester ? f.isRequesterMuted() : f.isAddresseeMuted());
                dto.setBlocked(f.isBlocked());
            }
        }

        // 3. Add groups
        List<ChatGroupMember> groupMemberships = chatGroupMemberRepository.findByUserUid(userId);
        for (ChatGroupMember gm : groupMemberships) {
            ChatGroup group = gm.getGroup();
            ChatContactDto dto = createGroupContactDto(group, gm, userId);
            contactMap.put("GROUP_" + group.getId(), dto);
        }

        if (!SystemAssistantInitializer.ASSISTANT_UID.equals(userId)) {
            userRepository.findByUid(SystemAssistantInitializer.ASSISTANT_UID).ifPresent(assistant -> {
                String key = "USER_" + assistant.getUid();
                contactMap.putIfAbsent(key, createChatContactDto(assistant, userId));
            });
        }

        return contactMap.values().stream()
                .sorted(Comparator.comparing(ChatContactDto::isTop).reversed()
                        .thenComparing(Comparator.comparing(ChatContactDto::getLastMessageTime,
                                Comparator.nullsLast(Comparator.reverseOrder()))))
                .collect(Collectors.toList());
    }

    private ChatContactDto createChatContactDto(User user, String currentUserId) {
        ChatContactDto dto = new ChatContactDto();
        dto.setUid(user.getUid());
        dto.setNickname(UserNameUtils.resolveDisplayName(user));
        dto.setAvatar(user.getAvatar());
        dto.setRoles(user.getRoles().stream()
                .map(com.example.subject_competition_management_system.entity.Role::getRoleCode)
                .collect(Collectors.toList()));
        dto.setLastLoginTime(user.getLastLoginTime());
        dto.setType("USER");

        // Settings from friendship if exists
        friendshipRepository.findFriendshipBetween(currentUserId, user.getUid()).ifPresent(f -> {
            boolean isRequester = f.getRequester().getUid().equals(currentUserId);
            dto.setTop(isRequester ? f.isRequesterTop() : f.isAddresseeTop());
            dto.setMuted(isRequester ? f.isRequesterMuted() : f.isAddresseeMuted());
            dto.setBlocked(f.isBlocked());
        });

        // Last message
        List<ChatMessage> lastMsgs = chatMessageRepository.findLastMessages(currentUserId, user.getUid(),
                PageRequest.of(0, 1));
        if (!lastMsgs.isEmpty()) {
            ChatMessage lastMsg = lastMsgs.get(0);
            dto.setLastMessage(lastMsg.isRecalled() ? "消息已撤回" : lastMsg.getContent());
            dto.setLastMessageTime(lastMsg.getCreateTime());
        }

        // Unread count
        dto.setUnreadCount(chatMessageRepository.countUnreadMessages(currentUserId, user.getUid()));

        return dto;
    }

    private ChatContactDto createGroupContactDto(ChatGroup group, ChatGroupMember gm, String currentUserId) {
        ChatContactDto dto = new ChatContactDto();
        dto.setUid(String.valueOf(group.getId()));
        dto.setNickname(group.getName());
        dto.setAvatar(group.getAvatar());
        dto.setType("GROUP");
        dto.setCreatorId(group.getCreator().getUid());
        if (group.getTeam() != null) {
            dto.setTeamId(group.getTeam().getId());
            dto.setRegStartReminders(group.getRegStartReminders());
            dto.setRegEndReminders(group.getRegEndReminders());
            dto.setCompStartReminders(group.getCompStartReminders());
            dto.setCompEndReminders(group.getCompEndReminders());
        }
        dto.setMuted(gm.isMuted());
        dto.setTop(gm.isTop());

        List<ChatMessage> lastMsgs = chatMessageRepository.findLastGroupMessages(Objects.requireNonNull(group.getId()), PageRequest.of(0, 1));
        if (!lastMsgs.isEmpty()) {
            ChatMessage lastMsg = lastMsgs.get(0);
            dto.setLastMessage(lastMsg.isRecalled() ? "消息已撤回" : lastMsg.getContent());
            dto.setLastMessageTime(lastMsg.getCreateTime());
        }

        dto.setUnreadCount(
                chatMessageRepository.countUnreadGroupMessages(Objects.requireNonNull(group.getId()), gm.getLastReadTime(), currentUserId));
        return dto;
    }

    @Transactional
    public void toggleBlacklist(String userId, String contactId) {
        Friendship friendship = friendshipRepository.findFriendshipBetween(userId, contactId)
                .orElseGet(() -> {
                    Friendship f = new Friendship();
                    f.setRequester(userRepository.findByUid(userId)
                            .orElseThrow(() -> new RuntimeException("User not found: " + userId)));
                    f.setAddressee(userRepository.findByUid(contactId)
                            .orElseThrow(() -> new RuntimeException("Contact not found: " + contactId)));
                    f.setStatus("NONE");
                    return f;
                });

        friendship.setBlocked(!friendship.isBlocked());
        friendshipRepository.save(friendship);
    }

    @Transactional
    public void toggleTop(String userId, String contactId, String type) {
        if ("USER".equals(type)) {
            Friendship f = friendshipRepository.findFriendshipBetween(userId, contactId)
                    .orElseGet(() -> {
                        Friendship newF = new Friendship();
                        newF.setRequester(userRepository.findByUid(userId)
                                .orElseThrow(() -> new RuntimeException("User not found: " + userId)));
                        newF.setAddressee(userRepository.findByUid(contactId)
                                .orElseThrow(() -> new RuntimeException("Contact not found: " + contactId)));
                        newF.setStatus("NONE");
                        return newF;
                    });

            if (f.getRequester().getUid().equals(userId)) {
                f.setRequesterTop(!f.isRequesterTop());
            } else {
                f.setAddresseeTop(!f.isAddresseeTop());
            }
            friendshipRepository.save(f);
        } else if ("GROUP".equals(type)) {
            ChatGroupMember gm = chatGroupMemberRepository.findByGroupIdAndUserUid(Long.parseLong(contactId), userId)
                    .orElseThrow(() -> new RuntimeException("不是群成员"));
            gm.setTop(!gm.isTop());
            chatGroupMemberRepository.save(gm);
        }
    }

    @Transactional
    public void toggleMute(String userId, String contactId, String type) {
        if ("USER".equals(type)) {
            Friendship f = friendshipRepository.findFriendshipBetween(userId, contactId)
                    .orElseGet(() -> {
                        Friendship newF = new Friendship();
                        newF.setRequester(userRepository.findByUid(userId)
                                .orElseThrow(() -> new RuntimeException("User not found: " + userId)));
                        newF.setAddressee(userRepository.findByUid(contactId)
                                .orElseThrow(() -> new RuntimeException("Contact not found: " + contactId)));
                        newF.setStatus("NONE");
                        return newF;
                    });

            if (f.getRequester().getUid().equals(userId)) {
                f.setRequesterMuted(!f.isRequesterMuted());
            } else {
                f.setAddresseeMuted(!f.isAddresseeMuted());
            }
            friendshipRepository.save(f);
        } else if ("GROUP".equals(type)) {
            ChatGroupMember gm = chatGroupMemberRepository.findByGroupIdAndUserUid(Long.parseLong(contactId), userId)
                    .orElseThrow(() -> new RuntimeException("不是群成员"));
            gm.setMuted(!gm.isMuted());
            chatGroupMemberRepository.save(gm);
        }
    }

    @Transactional
    public void clearHistory(String userId, String contactId, String type) {
        if ("USER".equals(type)) {
            chatMessageRepository.deleteChatHistory(userId, contactId);
        } else if ("GROUP".equals(type)) {
            // Check if user is a member of the group
            ChatGroupMember gm = chatGroupMemberRepository.findByGroupIdAndUserUid(Long.parseLong(contactId), userId)
                    .orElseThrow(() -> new RuntimeException("不是群成员"));

            ChatGroup group = gm.getGroup();
            if (group.getCreator().getUid().equals(userId)) {
                // Owner deletes for everyone
                chatMessageRepository.deleteByGroupId(Long.parseLong(contactId));
            } else {
                // Non-owner: for now, we just update the lastReadTime to "hide" previous
                // messages
                // In a more complex system, we'd have a separate 'deletedHistoryTime' field
                gm.setLastReadTime(java.time.LocalDateTime.now());
                chatGroupMemberRepository.save(gm);
            }
        }
    }

    private AiChatResponse parseAiPayload(String payload) {
        if (payload == null || payload.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(payload, AiChatResponse.class);
        } catch (Exception ex) {
            return null;
        }
    }

    @Transactional
    public ChatGroup updateGroupInfo(String userId, Long groupId, String name, String avatar) {
        ChatGroup group = chatGroupRepository.findById(Objects.requireNonNull(groupId))
                .orElseThrow(() -> new RuntimeException("群组不存在"));

        if (!group.getCreator().getUid().equals(userId)) {
            throw new RuntimeException("只有群主可以修改群信息");
        }

        if (name != null && !name.trim().isEmpty()) {
            group.setName(name);
        }
        if (avatar != null) {
            group.setAvatar(avatar);
        }

        return chatGroupRepository.save(group);
    }

    @Transactional(readOnly = true)
    public List<ChatMessageResponse.SenderInfo> getGroupMembers(Long groupId) {
        List<ChatGroupMember> members = chatGroupMemberRepository.findByGroupId(Objects.requireNonNull(groupId));
        return members.stream().map(gm -> {
            User user = gm.getUser();
            ChatMessageResponse.SenderInfo info = new ChatMessageResponse.SenderInfo();
            info.setUid(user.getUid());
            info.setNickname(UserNameUtils.resolveDisplayName(user));
            info.setAvatar(user.getAvatar());
            info.setLastLoginTime(user.getLastLoginTime());
            info.setRoles(user.getRoles().stream()
                    .map(com.example.subject_competition_management_system.entity.Role::getRoleCode)
                    .collect(Collectors.toList()));
            return info;
        }).collect(Collectors.toList());
    }

    @Transactional
    public ChatGroup createGroup(String userId,
            com.example.subject_competition_management_system.dto.chat.CreateGroupRequest request) {
        if (request.getMemberIds() == null || request.getMemberIds().size() < 2) {
            throw new RuntimeException("至少需要选择2名成员（不包含发起者）");
        }

        if (request.getName() == null || request.getName().trim().isEmpty()) {
            throw new RuntimeException("群名称不能为空");
        }

        User creator = userRepository.findByUid(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        ChatGroup group = new ChatGroup();
        group.setName(request.getName());
        // 使用群组名称生成琥珀色头像
        group.setAvatar(AvatarUtils.generateDefaultAvatar(request.getName(), "f59e0b"));
        group.setCreator(creator);
        group = chatGroupRepository.save(group);

        // Add creator
        ChatGroupMember creatorMember = new ChatGroupMember();
        creatorMember.setGroup(group);
        creatorMember.setUser(creator);
        creatorMember.setRole("OWNER");
        chatGroupMemberRepository.save(creatorMember);

        // Add other members
        for (String memberId : request.getMemberIds()) {
            if (memberId.equals(userId))
                continue; // Skip if selected self

            User member = userRepository.findByUid(memberId)
                    .orElseThrow(() -> new RuntimeException("用户不存在: " + memberId));

            ChatGroupMember gm = new ChatGroupMember();
            gm.setGroup(group);
            gm.setUser(member);
            gm.setRole("MEMBER");
            chatGroupMemberRepository.save(gm);
        }

        return group;
    }

    @Transactional
    public ChatGroup createGroupFromTeam(String userId, Long teamId) {
        Team team = teamRepository.findById(Objects.requireNonNull(teamId))
                .orElseThrow(() -> new RuntimeException("队伍不存在"));

        // Check competition status
        if (Competition.STATUS_ENDED.equals(team.getCompetition().getStatus())) {
            throw new RuntimeException("竞赛已结束，无法创建群聊");
        }

        boolean isCaptain = team.getCaptain().getUid().equals(userId);
        boolean isAdvisor = false;

        if (!isCaptain) {
            // Check if advisor
            java.util.Optional<TeamMember> memberOpt = teamMemberRepository.findByTeamIdAndUserUid(teamId, userId);
            if (memberOpt.isPresent() && "ADVISOR".equals(memberOpt.get().getRole())) {
                isAdvisor = true;
            }
        }

        if (!isCaptain && !isAdvisor) {
            throw new RuntimeException("只有队长或指导老师可以一键创建群聊");
        }

        List<TeamMember> members = teamMemberRepository.findByTeamId(teamId);
        if (members.size() < 3) {
            throw new RuntimeException("队伍人数不足3人，无法创建群聊");
        }

        // 检查是否已经创建过群聊
        Optional<ChatGroup> existingGroup = chatGroupRepository.findByTeamId(teamId);
        if (existingGroup.isPresent()) {
            return existingGroup.get();
        }

        ChatGroup group = new ChatGroup();
        group.setName(team.getName());
        // 设置群组头像：使用队伍名称生成琥珀色头像
        group.setAvatar(AvatarUtils.generateDefaultAvatar(team.getName(), "f59e0b"));
        User creator = userRepository.findByUid(userId).orElseThrow();
        group.setCreator(creator);
        group.setTeam(team);
        group = chatGroupRepository.save(group);

        for (TeamMember tm : members) {
            ChatGroupMember gm = new ChatGroupMember();
            gm.setGroup(group);
            gm.setUser(tm.getUser());
            // If the user is the one who created the group, make them OWNER
            if (tm.getUser().getUid().equals(userId)) {
                gm.setRole("OWNER");
            } else if (tm.getUser().getUid().equals(team.getCaptain().getUid())) {
                // Make captain ADMIN if teacher created it? Or just MEMBER?
                // Let's make captain ADMIN if teacher created it.
                if (isAdvisor) {
                    gm.setRole("ADMIN");
                } else {
                    gm.setRole("MEMBER");
                }
            } else {
                gm.setRole("MEMBER");
            }
            chatGroupMemberRepository.save(gm);
        }

        return group;
    }

    @Transactional
    public void remindCaptainToCreateGroup(String userId, Long teamId) {
        Team team = teamRepository.findById(Objects.requireNonNull(teamId))
                .orElseThrow(() -> new RuntimeException("队伍不存在"));

        // Check if user is a member
        if (teamMemberRepository.findByTeamIdAndUserUid(teamId, userId).isEmpty()) {
            throw new RuntimeException("您不是该队伍成员");
        }

        // Check team size
        List<TeamMember> members = teamMemberRepository.findByTeamId(teamId);
        if (members.size() < 3) {
            throw new RuntimeException("队伍人数不足3人，无法创建群聊");
        }

        // Check competition status
        if (Competition.STATUS_ENDED.equals(team.getCompetition().getStatus())) {
            throw new RuntimeException("竞赛已结束，无法创建群聊");
        }

        // Check if group already exists
        if (chatGroupRepository.findByTeamId(teamId).isPresent()) {
            throw new RuntimeException("群聊已存在");
        }

        User user = userRepository.findByUid(userId).orElseThrow(() -> new RuntimeException("用户不存在"));

        notificationService.sendNotification(
                team.getCaptain().getUid(),
                "TEAM_REMINDER",
                "建群提醒",
                "队员 " + UserNameUtils.resolveDisplayName(user) + " 提醒您为队伍 " + team.getName()
                        + " 创建交流群。",
                teamId);
    }

    @Transactional
    public void inviteToGroup(String requesterId, Long groupId, List<String> userIds) {
        ChatGroup group = chatGroupRepository.findById(Objects.requireNonNull(groupId))
                .orElseThrow(() -> new RuntimeException("群组不存在"));

        // Restrict modification for team-generated groups
        if (group.getTeam() != null) {
            throw new RuntimeException("组队生成的群聊成员由队伍自动管理，不可手动邀请");
        }

        // Check if requester is a member
        if (!chatGroupMemberRepository.existsByGroupIdAndUserUid(groupId, requesterId)) {
            throw new RuntimeException("您不是群成员，无法邀请");
        }

        for (String uid : userIds) {
            if (chatGroupMemberRepository.existsByGroupIdAndUserUid(groupId, uid)) {
                continue; // Already a member
            }
            User user = userRepository.findByUid(uid)
                    .orElseThrow(() -> new RuntimeException("用户不存在: " + uid));

            ChatGroupMember gm = new ChatGroupMember();
            gm.setGroup(group);
            gm.setUser(user);
            gm.setRole("MEMBER");
            chatGroupMemberRepository.save(gm);
        }
    }

    @Transactional
    public void kickFromGroup(String requesterId, Long groupId, String targetUserId) {
        ChatGroup group = chatGroupRepository.findById(Objects.requireNonNull(groupId))
                .orElseThrow(() -> new RuntimeException("群组不存在"));

        // Restrict modification for team-generated groups
        if (group.getTeam() != null) {
            throw new RuntimeException("组队生成的群聊成员由队伍自动管理，不可手动踢人");
        }

        if (!group.getCreator().getUid().equals(requesterId)) {
            throw new RuntimeException("只有群主可以踢人");
        }

        if (requesterId.equals(targetUserId)) {
            throw new RuntimeException("不能踢自己，请使用解散群组功能");
        }

        ChatGroupMember gm = chatGroupMemberRepository.findByGroupIdAndUserUid(groupId, targetUserId)
                .orElseThrow(() -> new RuntimeException("该用户不是群成员"));

        chatGroupMemberRepository.delete(Objects.requireNonNull(gm));
    }

    @Transactional
    public void quitGroup(String userId, Long groupId) {
        ChatGroup group = chatGroupRepository.findById(Objects.requireNonNull(groupId))
                .orElseThrow(() -> new RuntimeException("群组不存在"));

        // Restrict modification for team-generated groups
        if (group.getTeam() != null) {
            throw new RuntimeException("组队生成的群聊成员由队伍自动管理，请通过退出队伍来退出群聊");
        }

        if (group.getCreator().getUid().equals(userId)) {
            throw new RuntimeException("群主不能退出群聊，请选择解散群聊或转让群主");
        }

        ChatGroupMember gm = chatGroupMemberRepository.findByGroupIdAndUserUid(groupId, userId)
                .orElseThrow(() -> new RuntimeException("您不是群成员"));

        chatGroupMemberRepository.delete(Objects.requireNonNull(gm));
    }

    @Transactional
    public void dissolveGroup(String userId, Long groupId) {
        ChatGroup group = chatGroupRepository.findById(Objects.requireNonNull(groupId))
                .orElseThrow(() -> new RuntimeException("群组不存在"));

        if (!group.getCreator().getUid().equals(userId)) {
            throw new RuntimeException("只有群主可以解散群聊");
        }

        // Delete all members
        List<ChatGroupMember> members = chatGroupMemberRepository.findByGroupId(groupId);
        chatGroupMemberRepository.deleteAll(Objects.requireNonNull(members));

        // Delete all messages (optional, but cleaner)
        chatMessageRepository.deleteByGroupId(groupId);

        // Delete group
        chatGroupRepository.delete(group);
    }

    @Transactional
    public ChatGroup updateGroupReminders(String userId, Long groupId, String regStart, String regEnd, String compStart,
            String compEnd) {
        ChatGroup group = chatGroupRepository.findById(Objects.requireNonNull(groupId))
                .orElseThrow(() -> new RuntimeException("群组不存在"));

        if (!group.getCreator().getUid().equals(userId)) {
            throw new RuntimeException("只有群主可以修改提醒设置");
        }

        if (group.getTeam() == null) {
            throw new RuntimeException("该群聊未绑定队伍，无法设置竞赛提醒");
        }

        if (regStart != null)
            group.setRegStartReminders(regStart);
        if (regEnd != null)
            group.setRegEndReminders(regEnd);
        if (compStart != null)
            group.setCompStartReminders(compStart);
        if (compEnd != null)
            group.setCompEndReminders(compEnd);

        return chatGroupRepository.save(group);
    }
}
