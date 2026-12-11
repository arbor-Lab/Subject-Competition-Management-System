package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.entity.ChatMessage;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.repository.ChatMessageRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ChatServiceTest {

    @Mock
    private ChatMessageRepository chatMessageRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private ChatService chatService;

    private User sender;
    private User receiver;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        sender = new User();
        sender.setUid("2024010001");
        sender.setNickname("Sender");

        receiver = new User();
        receiver.setUid("2024010002");
        receiver.setNickname("Receiver");
    }

    @Test
    void testSendMessageWithReply() {
        ChatMessage originalMsg = new ChatMessage();
        originalMsg.setId(100L);
        originalMsg.setContent("Original");
        originalMsg.setSender(receiver);
        originalMsg.setCreateTime(LocalDateTime.now().minusMinutes(1));

        when(userRepository.findByUid("2024010001")).thenReturn(Optional.of(sender));
        when(userRepository.findByUid("2024010002")).thenReturn(Optional.of(receiver));
        when(chatMessageRepository.findById(100L)).thenReturn(Optional.of(originalMsg));
        when(chatMessageRepository.save(any(ChatMessage.class))).thenAnswer(i -> i.getArguments()[0]);

        ChatMessage sentMsg = chatService.sendMessage("2024010001", "2024010002", null, "Reply", 100L);

        assertNotNull(sentMsg);
        if (sentMsg != null) {
            assertEquals("Reply", sentMsg.getContent());
            assertEquals(originalMsg, sentMsg.getReplyTo());
        }
        verify(chatMessageRepository).save(any(ChatMessage.class));
    }

    @Test
    void testRecallMessageSuccess() {
        ChatMessage msg = new ChatMessage();
        msg.setId(200L);
        msg.setSender(sender);
        msg.setCreateTime(LocalDateTime.now());
        msg.setRecalled(false);

        when(chatMessageRepository.findById(200L)).thenReturn(Optional.of(msg));

        chatService.recallMessage("2024010001", 200L);

        if (msg != null) {
            assertTrue(msg.isRecalled());
        }
        verify(chatMessageRepository).save(msg);
    }

    @Test
    void testRecallMessageFailNotSender() {
        ChatMessage msg = new ChatMessage();
        msg.setId(200L);
        msg.setSender(sender);
        msg.setCreateTime(LocalDateTime.now());

        when(chatMessageRepository.findById(200L)).thenReturn(Optional.of(msg));

        Exception exception = assertThrows(RuntimeException.class, () -> {
            chatService.recallMessage("2024010002", 200L); // 2024010002 is not sender
        });

        assertEquals("只能撤回自己发送的消息", exception.getMessage());
        assertFalse(msg.isRecalled());
    }

    @Test
    void testRecallMessageFailTimeout() {
        ChatMessage msg = new ChatMessage();
        msg.setId(200L);
        msg.setSender(sender);
        // Set create time to 3 minutes ago
        msg.setCreateTime(LocalDateTime.now().minusMinutes(3));

        when(chatMessageRepository.findById(200L)).thenReturn(Optional.of(msg));

        Exception exception = assertThrows(RuntimeException.class, () -> {
            chatService.recallMessage("2024010001", 200L);
        });

        assertEquals("消息发送已超过2分钟，无法撤回", exception.getMessage());
        assertFalse(msg.isRecalled());
    }
}
