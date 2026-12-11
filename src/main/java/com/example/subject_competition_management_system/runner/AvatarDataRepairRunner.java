package com.example.subject_competition_management_system.runner;

import com.example.subject_competition_management_system.entity.ChatGroup;
import com.example.subject_competition_management_system.entity.Role;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.entity.UserProfile;
import com.example.subject_competition_management_system.repository.ChatGroupRepository;
import com.example.subject_competition_management_system.repository.UserProfileRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.utils.AvatarUtils;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Component
@Order(1)
public class AvatarDataRepairRunner implements CommandLineRunner {

    private static final String REVIEW_ROBOT_UID = "9999999999";
    private static final String REVIEW_ROBOT_AVATAR =
            "https://api.dicebear.com/7.x/initials/svg?seed=%E8%AF%84%E5%AE%A1&backgroundColor=1e3a8a&fontSize=40&scale=80";
    private static final String SYSTEM_ASSISTANT_UID = "SYS_AST_99";
    private static final String SYSTEM_ASSISTANT_AVATAR =
            "https://api.dicebear.com/7.x/bottts/svg?seed=assistant&backgroundColor=b6e3f4";

    private final UserRepository userRepository;
    private final ChatGroupRepository chatGroupRepository;
    private final UserProfileRepository userProfileRepository;

    public AvatarDataRepairRunner(UserRepository userRepository, ChatGroupRepository chatGroupRepository,
                                  UserProfileRepository userProfileRepository) {
        this.userRepository = userRepository;
        this.chatGroupRepository = chatGroupRepository;
        this.userProfileRepository = userProfileRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        long repairedUsers = repairUsers();
        long repairedGroups = repairGroups();
        System.out.println(">>> [AvatarDataRepairRunner] Repaired user avatars: " + repairedUsers);
        System.out.println(">>> [AvatarDataRepairRunner] Repaired group avatars: " + repairedGroups);
    }

    private long repairUsers() {
        List<User> users = userRepository.findAll();
        long repaired = 0;
        for (User user : users) {
            String expectedAvatar = resolveExpectedUserAvatar(user);
            if (expectedAvatar == null || expectedAvatar.equals(user.getAvatar())) {
                continue;
            }
            user.setAvatar(expectedAvatar);
            userRepository.save(user);
            repaired++;
        }
        return repaired;
    }

    private String resolveExpectedUserAvatar(User user) {
        if (REVIEW_ROBOT_UID.equals(user.getUid())) {
            return REVIEW_ROBOT_AVATAR.equals(user.getAvatar()) ? null : REVIEW_ROBOT_AVATAR;
        }
        if (SYSTEM_ASSISTANT_UID.equals(user.getUid())) {
            return SYSTEM_ASSISTANT_AVATAR.equals(user.getAvatar()) ? null : SYSTEM_ASSISTANT_AVATAR;
        }
        if (AvatarUtils.isStoredUploadAvatar(user.getAvatar())) {
            return null;
        }
        if (user.getNickname() == null || user.getNickname().isBlank()) {
            UserProfile profile = userProfileRepository.findByUserId(user.getUid()).orElse(null);
            if (profile == null || profile.getRealName() == null || profile.getRealName().isBlank()) {
                return null;
            }
        }

        String realName = userProfileRepository.findByUserId(user.getUid())
                .map(UserProfile::getRealName)
                .orElse(null);
        String hexColor = AvatarUtils.getColorByRole(user.getRoles().stream()
                .map(Role::getRoleCode)
                .collect(Collectors.toSet()));
        String avatarName = AvatarUtils.resolveAvatarName(
                realName,
                user.getNickname(),
                user.getUid(),
                user.getRoles().stream().map(Role::getRoleCode).collect(Collectors.toSet()));
        String expectedAvatar = AvatarUtils.generateDefaultAvatar(avatarName, hexColor);
        return expectedAvatar.equals(user.getAvatar()) ? null : expectedAvatar;
    }

    private long repairGroups() {
        List<ChatGroup> groups = chatGroupRepository.findAll();
        long repaired = 0;
        for (ChatGroup group : groups) {
            if (AvatarUtils.isSupportedAvatarValue(group.getAvatar())) {
                continue;
            }
            group.setAvatar(AvatarUtils.generateDefaultAvatar(group.getName(), "f59e0b"));
            chatGroupRepository.save(group);
            repaired++;
        }
        return repaired;
    }
}
