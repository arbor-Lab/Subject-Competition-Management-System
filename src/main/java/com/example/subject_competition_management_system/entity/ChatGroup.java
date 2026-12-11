package com.example.subject_competition_management_system.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Entity
@Table(name = "chat_groups")
public class ChatGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    private String avatar;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creator_id", nullable = false)
    private User creator;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id")
    private Team team;

    @Column(name = "create_time")
    private LocalDateTime createTime;

    @Column(name = "update_time")
    private LocalDateTime updateTime;

    @OneToMany(mappedBy = "group", cascade = CascadeType.ALL, orphanRemoval = true)
    private java.util.List<ChatGroupReminder> reminders = new java.util.ArrayList<>();

    @PrePersist
    protected void onCreate() {
        createTime = LocalDateTime.now();
        updateTime = LocalDateTime.now();
        ensureAvatar();
    }

    @PreUpdate
    protected void onUpdate() {
        updateTime = LocalDateTime.now();
        ensureAvatar();
    }

    private void ensureAvatar() {
        if (com.example.subject_competition_management_system.utils.AvatarUtils.shouldGenerateDefaultAvatar(this.avatar)) {
            // 群组统一使用琥珀色 f59e0b
            this.avatar = com.example.subject_competition_management_system.utils.AvatarUtils.generateDefaultAvatar(this.name, "f59e0b");
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAvatar() {
        return avatar;
    }

    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }

    public User getCreator() {
        return creator;
    }

    public void setCreator(User creator) {
        this.creator = creator;
    }

    public Team getTeam() {
        return team;
    }

    public void setTeam(Team team) {
        this.team = team;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public java.util.List<ChatGroupReminder> getReminders() {
        return reminders;
    }

    public void setReminders(java.util.List<ChatGroupReminder> reminders) {
        this.reminders = reminders;
    }

    public String getRegStartReminders() {
        return getReminderString("REG_START");
    }

    public void setRegStartReminders(String reminders) {
        setReminderString("REG_START", reminders);
    }

    public String getRegEndReminders() {
        return getReminderString("REG_END");
    }

    public void setRegEndReminders(String reminders) {
        setReminderString("REG_END", reminders);
    }

    public String getCompStartReminders() {
        return getReminderString("COMP_START");
    }

    public void setCompStartReminders(String reminders) {
        setReminderString("COMP_START", reminders);
    }

    public String getCompEndReminders() {
        return getReminderString("COMP_END");
    }

    public void setCompEndReminders(String reminders) {
        setReminderString("COMP_END", reminders);
    }

    private String getReminderString(String reminderType) {
        if (reminders == null || reminders.isEmpty()) {
            return null;
        }

        List<Integer> hours = reminders.stream()
                .filter(Objects::nonNull)
                .filter(reminder -> reminderType.equals(reminder.getReminderType()))
                .map(ChatGroupReminder::getHoursBefore)
                .filter(Objects::nonNull)
                .sorted((a, b) -> Integer.compare(b, a))
                .collect(Collectors.toList());

        if (hours.isEmpty()) {
            return null;
        }

        return hours.stream()
                .map(String::valueOf)
                .collect(Collectors.joining(","));
    }

    private void setReminderString(String reminderType, String reminderValues) {
        if (reminders == null) {
            reminders = new ArrayList<>();
        }

        reminders.removeIf(reminder -> reminder != null && reminderType.equals(reminder.getReminderType()));

        if (reminderValues == null || reminderValues.trim().isEmpty()) {
            return;
        }

        for (String part : reminderValues.split(",")) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            try {
                ChatGroupReminder reminder = new ChatGroupReminder(this, reminderType, Integer.parseInt(trimmed));
                reminders.add(reminder);
            } catch (NumberFormatException ignored) {
                // Ignore malformed values to preserve backward compatibility with legacy payloads.
            }
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ChatGroup chatGroup = (ChatGroup) o;
        return Objects.equals(id, chatGroup.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
