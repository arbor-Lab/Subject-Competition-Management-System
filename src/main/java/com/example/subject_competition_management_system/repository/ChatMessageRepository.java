package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import org.springframework.data.domain.Pageable;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    @Query("SELECT m FROM ChatMessage m LEFT JOIN FETCH m.replyTo WHERE (m.sender.uid = :userId AND m.receiver.uid = :otherUserId) OR (m.sender.uid = :otherUserId AND m.receiver.uid = :userId) ORDER BY m.createTime ASC")
    List<ChatMessage> findChatHistory(String userId, String otherUserId);

    @Query("SELECT m FROM ChatMessage m WHERE m.receiver.uid = :userId AND m.sender.uid = :senderId AND m.isRead = false")
    List<ChatMessage> findUnreadMessages(String userId, String senderId);

    @Query("SELECT m FROM ChatMessage m WHERE (m.sender.uid = :userId AND m.receiver.uid = :otherUserId) OR (m.sender.uid = :otherUserId AND m.receiver.uid = :userId) ORDER BY m.createTime DESC")
    List<ChatMessage> findLastMessages(String userId, String otherUserId, Pageable pageable);

    @Query("SELECT COUNT(m) FROM ChatMessage m WHERE m.receiver.uid = :userId AND m.sender.uid = :senderId AND m.isRead = false")
    int countUnreadMessages(String userId, String senderId);

    @Query("SELECT COUNT(m) FROM ChatMessage m WHERE m.receiver.uid = :userId AND m.isRead = false")
    int countUnreadMessagesForUser(String userId);

    @Query("SELECT m FROM ChatMessage m LEFT JOIN FETCH m.replyTo WHERE m.group.id = :groupId ORDER BY m.createTime ASC")
    List<ChatMessage> findGroupChatHistory(Long groupId);

    @Query("SELECT m FROM ChatMessage m WHERE m.group.id = :groupId ORDER BY m.createTime DESC")
    List<ChatMessage> findLastGroupMessages(Long groupId, Pageable pageable);

    @Query("SELECT COUNT(m) FROM ChatMessage m WHERE m.group.id = :groupId AND m.createTime > :lastReadTime AND m.sender.uid != :userId")
    int countUnreadGroupMessages(Long groupId, java.time.LocalDateTime lastReadTime, String userId);

    @Query("SELECT m.group.id FROM ChatMessage m WHERE m.group.id IS NOT NULL AND m.sender.uid = :userId")
    List<Long> findGroupsWithUserMessages(String userId);

    @Query("SELECT DISTINCT CASE WHEN m.sender.uid = :userId THEN m.receiver.uid ELSE m.sender.uid END FROM ChatMessage m WHERE (m.sender.uid = :userId AND m.receiver.uid IS NOT NULL) OR (m.receiver.uid = :userId)")
    List<String> findUserIdsWithMessages(String userId);

    @Modifying
    @Transactional
    @Query("DELETE FROM ChatMessage m WHERE (m.sender.uid = :userId AND m.receiver.uid = :otherUserId) OR (m.sender.uid = :otherUserId AND m.receiver.uid = :userId)")
    void deleteChatHistory(String userId, String otherUserId);

    @Modifying
    @Transactional
    @Query("DELETE FROM ChatMessage m WHERE m.group.id = :groupId")
    void deleteByGroupId(Long groupId);
}
