package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.entity.ChatMessage;
import com.example.subject_competition_management_system.security.services.UserDetailsImpl;
import com.example.subject_competition_management_system.service.ChatService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

import com.example.subject_competition_management_system.dto.chat.ChatContactDto;
import com.example.subject_competition_management_system.dto.chat.ChatMessageResponse;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    @Autowired
    private ChatService chatService;

    @GetMapping("/contacts")
    public ResponseEntity<List<ChatContactDto>> getContacts() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(chatService.getChatContacts(userDetails.getUid()));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<Integer> getTotalUnreadCount() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(chatService.getTotalUnreadCount(userDetails.getUid()));
    }

    @PostMapping("/send")
    public ResponseEntity<ChatMessageResponse> sendMessage(@RequestBody Map<String, Object> payload) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        
        String receiverId = payload.get("receiverId") != null ? payload.get("receiverId").toString() : null;
        Long groupId = payload.get("groupId") != null ? Long.valueOf(payload.get("groupId").toString()) : null;
        String content = (String) payload.get("content");
        Long replyToId = payload.get("replyToId") != null ? Long.valueOf(payload.get("replyToId").toString()) : null;
        
        ChatMessage message = chatService.sendMessage(userDetails.getUid(), receiverId, groupId, content, replyToId);
        return ResponseEntity.ok(chatService.convertToResponse(message));
    }

    @PostMapping("/recall/{messageId}")
    public ResponseEntity<?> recallMessage(@PathVariable Long messageId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        chatService.recallMessage(userDetails.getUid(), messageId);
        return ResponseEntity.ok("消息已撤回");
    }

    @PostMapping("/read/{contactId}")
    public ResponseEntity<?> markAsRead(@PathVariable String contactId, @RequestParam(defaultValue = "USER") String type) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        chatService.markAsRead(userDetails.getUid(), contactId, type);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/history/{otherUserId}")
    public ResponseEntity<List<ChatMessageResponse>> getHistory(@PathVariable String otherUserId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(chatService.getChatHistory(userDetails.getUid(), otherUserId));
    }

    @GetMapping("/history/group/{groupId}")
    public ResponseEntity<List<ChatMessageResponse>> getGroupHistory(@PathVariable Long groupId) {
        return ResponseEntity.ok(chatService.getGroupChatHistory(groupId));
    }

    @PostMapping("/group/create-from-team/{teamId}")
    public ResponseEntity<?> createGroupFromTeam(@PathVariable Long teamId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(chatService.createGroupFromTeam(userDetails.getUid(), teamId));
    }

    @PostMapping("/group/create")
    public ResponseEntity<?> createGroup(@RequestBody com.example.subject_competition_management_system.dto.chat.CreateGroupRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(chatService.createGroup(userDetails.getUid(), request));
    }

    @PostMapping("/group/remind-create/{teamId}")
    public ResponseEntity<?> remindCaptainToCreateGroup(@PathVariable Long teamId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        chatService.remindCaptainToCreateGroup(userDetails.getUid(), teamId);
        return ResponseEntity.ok("已提醒队长");
    }

    @PostMapping("/group/update/{groupId}")
    public ResponseEntity<?> updateGroupInfo(@PathVariable Long groupId, @RequestBody Map<String, String> payload) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(chatService.updateGroupInfo(userDetails.getUid(), groupId, payload.get("name"), payload.get("avatar")));
    }

    @GetMapping("/group/members/{groupId}")
    public ResponseEntity<List<ChatMessageResponse.SenderInfo>> getGroupMembers(@PathVariable Long groupId) {
        return ResponseEntity.ok(chatService.getGroupMembers(groupId));
    }

    @PostMapping("/settings/top/{contactId}")
    public ResponseEntity<?> toggleTop(@PathVariable String contactId, @RequestParam String type) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        chatService.toggleTop(userDetails.getUid(), contactId, type);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/settings/mute/{contactId}")
    public ResponseEntity<?> toggleMute(@PathVariable String contactId, @RequestParam String type) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        chatService.toggleMute(userDetails.getUid(), contactId, type);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/settings/blacklist/{friendId}")
    public ResponseEntity<?> toggleBlacklist(@PathVariable String friendId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        chatService.toggleBlacklist(userDetails.getUid(), friendId);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/settings/history/{contactId}")
    public ResponseEntity<?> clearHistory(@PathVariable String contactId, @RequestParam String type) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        chatService.clearHistory(userDetails.getUid(), contactId, type);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/group/{groupId}/invite")
    public ResponseEntity<?> inviteToGroup(@PathVariable Long groupId, @RequestBody List<String> userIds) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        chatService.inviteToGroup(userDetails.getUid(), groupId, userIds);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/group/{groupId}/kick/{userId}")
    public ResponseEntity<?> kickFromGroup(@PathVariable Long groupId, @PathVariable String userId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        chatService.kickFromGroup(userDetails.getUid(), groupId, userId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/group/{groupId}/quit")
    public ResponseEntity<?> quitGroup(@PathVariable Long groupId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        chatService.quitGroup(userDetails.getUid(), groupId);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/group/{groupId}")
    public ResponseEntity<?> dissolveGroup(@PathVariable Long groupId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        chatService.dissolveGroup(userDetails.getUid(), groupId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/group/reminders/{groupId}")
    public ResponseEntity<?> updateGroupReminders(@PathVariable Long groupId, @RequestBody Map<String, String> payload) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        chatService.updateGroupReminders(
            userDetails.getUid(), 
            groupId, 
            payload.get("regStart"), 
            payload.get("regEnd"), 
            payload.get("compStart"), 
            payload.get("compEnd")
        );
        return ResponseEntity.ok("更新成功");
    }
}
