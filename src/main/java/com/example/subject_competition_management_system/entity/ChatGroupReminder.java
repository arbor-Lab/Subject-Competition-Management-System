package com.example.subject_competition_management_system.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "chat_group_reminders")
public class ChatGroupReminder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    private ChatGroup group;

    @Column(name = "reminder_type", nullable = false)
    private String reminderType; // REG_START, REG_END, COMP_START, COMP_END

    @Column(name = "hours_before", nullable = false)
    private Integer hoursBefore;

    public ChatGroupReminder() {}

    public ChatGroupReminder(ChatGroup group, String reminderType, Integer hoursBefore) {
        this.group = group;
        this.reminderType = reminderType;
        this.hoursBefore = hoursBefore;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ChatGroup getGroup() { return group; }
    public void setGroup(ChatGroup group) { this.group = group; }
    public String getReminderType() { return reminderType; }
    public void setReminderType(String reminderType) { this.reminderType = reminderType; }
    public Integer getHoursBefore() { return hoursBefore; }
    public void setHoursBefore(Integer hoursBefore) { this.hoursBefore = hoursBefore; }
}
