package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.entity.ChatGroup;
import com.example.subject_competition_management_system.entity.ChatMessage;
import com.example.subject_competition_management_system.entity.Competition;
import com.example.subject_competition_management_system.repository.ChatGroupRepository;
import com.example.subject_competition_management_system.repository.ChatMessageRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class CompetitionReminderService {

    @Autowired
    private ChatGroupRepository chatGroupRepository;

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    @Autowired
    private ChatService chatService;

    // @Scheduled(cron = "0 * * * * *") // Every minute at :00 second
    @Transactional
    public void checkReminders() {
        List<ChatGroup> groups = chatGroupRepository.findByTeamIsNotNull();

        for (ChatGroup group : groups) {
            Competition comp = group.getTeam().getCompetition();
            if (comp == null)
                continue;

            checkEvent(group, comp.getRegStartTime(), group.getRegStartReminders(), "报名开始");
            checkEvent(group, comp.getRegEndTime(), group.getRegEndReminders(), "报名截止");
            checkEvent(group, comp.getCompStartTime(), group.getCompStartReminders(), "比赛开始");
            checkEvent(group, comp.getCompEndTime(), group.getCompEndReminders(), "比赛结束");
        }
    }

    private void checkEvent(ChatGroup group, LocalDateTime eventTime, String reminders, String eventName) {
        if (eventTime == null || reminders == null)
            return;

        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime eventTimeTrunc = eventTime.truncatedTo(ChronoUnit.MINUTES);

        // Always check "at the time" (immediate)
        if (now.isEqual(eventTimeTrunc)) {
            sendReminder(group, eventName + " 正在进行（或已到达时间点）！");
        }

        // Check configured offsets
        String[] parts = reminders.split(",");
        for (String part : parts) {
            try {
                int hours = Integer.parseInt(part.trim());
                if (hours <= 0)
                    continue; // 0 or negative is not a pre-reminder

                LocalDateTime reminderTime = eventTimeTrunc.minusHours(hours);
                if (now.isEqual(reminderTime)) {
                    sendReminder(group, "距离 " + eventName + " 还有 " + hours + " 小时。");
                }
            } catch (NumberFormatException e) {
                // ignore invalid format
            }
        }
    }

    private void sendReminder(ChatGroup group, String content) {
        ChatMessage message = new ChatMessage();
        message.setGroup(group);
        message.setSender(group.getCreator()); // Use creator as system sender
        message.setContent("【竞赛提醒】" + content);
        ChatMessage saved = chatMessageRepository.save(message);
        chatService.pushChatMessage(saved);
    }
}
