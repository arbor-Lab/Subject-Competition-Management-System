package com.example.subject_competition_management_system.config;

import com.example.subject_competition_management_system.entity.ChatGroup;
import com.example.subject_competition_management_system.entity.ExpertTag;
import com.example.subject_competition_management_system.entity.Friendship;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.repository.ChatGroupRepository;
import com.example.subject_competition_management_system.repository.ExpertTagRepository;
import com.example.subject_competition_management_system.repository.FriendshipRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.service.RecommendationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Component
@org.springframework.core.annotation.Order(1)
@ConditionalOnProperty(prefix = "app.seed", name = "startup-enabled", havingValue = "true")
public class DataInitializer implements CommandLineRunner {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FriendshipRepository friendshipRepository;

    @Autowired
    private ChatGroupRepository chatGroupRepository;

    @Autowired
    private ExpertTagRepository expertTagRepository;

    @Autowired
    private RecommendationService recommendationService;

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        System.out.println(">>> [DataInitializer] Checking and initializing data...");

        // 1. 修复用户头像
        fixUserAvatars();

        // 2. 修复群组头像
        fixGroupAvatars();

        // 3. 初始化好友关系
        createFriendship("何强", "Beatrice");
        createFriendship("何强", "梁秀英");
        createFriendship("Beatrice", "梁秀英");

        // 4. 初始化专家领域与关联技能
        initializeExpertTags();

        // 5. 同步历史奖项 XP (按照最新规则重算)
        System.out.println(">>> [DataInitializer] Syncing historical award XP...");
        recommendationService.syncAllUsersAwardXP();

        System.out.println(">>> [DataInitializer] Data initialization completed.");
    }

    private void initializeExpertTags() {
        ExpertTagCatalog.domainDefinitions().forEach(this::createOrUpdateExpertTag);
    }

    private void createOrUpdateExpertTag(ExpertTagCatalog.ExpertDomainDefinition definition) {
        Optional<ExpertTag> existing = expertTagRepository.findByNameIgnoreCase(definition.getName());
        ExpertTag tag = existing.orElse(new ExpertTag());
        tag.setName(definition.getName());
        tag.setGroupName(ExpertTagCatalog.DOMAIN_GROUP);
        tag.setDescription(definition.getDescription());
        expertTagRepository.save(tag);

        List<ExpertTag> relatedTags = new ArrayList<>();
        Set<String> normalizedNames = new LinkedHashSet<>();
        for (String relatedName : definition.getRelatedSkills()) {
            if (relatedName == null) {
                continue;
            }
            String normalized = relatedName.trim();
            if (normalized.isEmpty() || normalized.equalsIgnoreCase(definition.getName())) {
                continue;
            }
            normalizedNames.add(normalized.toLowerCase(Locale.ROOT));
        }

        for (String normalizedName : normalizedNames) {
            String displayName = definition.getRelatedSkills().stream()
                    .filter(name -> name != null && name.trim().equalsIgnoreCase(normalizedName))
                    .findFirst()
                    .map(String::trim)
                    .orElse(normalizedName);

            ExpertTag relatedTag = expertTagRepository.findByNameIgnoreCase(displayName).orElseGet(() -> {
                ExpertTag newTag = new ExpertTag();
                newTag.setName(displayName);
                newTag.setGroupName(ExpertTagCatalog.SKILL_GROUP);
                return expertTagRepository.save(newTag);
            });
            if (!ExpertTagCatalog.SKILL_GROUP.equals(relatedTag.getGroupName())) {
                relatedTag.setGroupName(ExpertTagCatalog.SKILL_GROUP);
                relatedTag = expertTagRepository.save(relatedTag);
            }
            relatedTags.add(relatedTag);
        }
        tag.setRelatedTags(relatedTags);
        expertTagRepository.save(tag);
        System.out.println("Initialized/Updated ExpertTag: " + definition.getName() + " with " + relatedTags.size() + " skills.");
    }

    private void fixUserAvatars() {
        List<User> users = userRepository.findAll();
        System.out.println(">>> [DataInitializer] Total users found: " + users.size());
        long count = 0;
        for (User user : users) {
            String oldAvatar = user.getAvatar();

            if (user.getNickname() != null
                    && !com.example.subject_competition_management_system.utils.AvatarUtils.isSupportedAvatarValue(user.getAvatar())) {
                String hexColor = com.example.subject_competition_management_system.utils.AvatarUtils.getColorByRole(
                        user.getRoles().stream()
                                .map(com.example.subject_competition_management_system.entity.Role::getRoleCode)
                                .collect(java.util.stream.Collectors.toSet()));
                user.setAvatar(com.example.subject_competition_management_system.utils.AvatarUtils
                        .generateDefaultAvatar(user.getNickname(), hexColor));
            }

            if (user.getAvatar() != null && !user.getAvatar().equals(oldAvatar)) {
                userRepository.save(user);
                count++;
            }
        }
        System.out.println(">>> [DataInitializer] Fixed " + count + " user avatars.");
    }

    private void fixGroupAvatars() {
        List<ChatGroup> groups = chatGroupRepository.findAll();
        System.out.println(">>> [DataInitializer] Total chat groups found: " + groups.size());
        long count = 0;
        for (ChatGroup group : groups) {
            String oldAvatar = group.getAvatar();
            if (!com.example.subject_competition_management_system.utils.AvatarUtils.isSupportedAvatarValue(oldAvatar)) {
                // 重新生成
                group.setAvatar(com.example.subject_competition_management_system.utils.AvatarUtils
                        .generateDefaultAvatar(group.getName(), "f59e0b"));
                chatGroupRepository.save(group);
                count++;
            }
        }
        System.out.println(">>> [DataInitializer] Fixed " + count + " group avatars.");
    }

    private void createFriendship(String nickname1, String nickname2) {
        Optional<User> u1Opt = userRepository.findAll().stream().filter(u -> nickname1.equals(u.getNickname()))
                .findFirst();
        Optional<User> u2Opt = userRepository.findAll().stream().filter(u -> nickname2.equals(u.getNickname()))
                .findFirst();

        if (u1Opt.isPresent() && u2Opt.isPresent()) {
            User u1 = u1Opt.get();
            User u2 = u2Opt.get();

            Optional<Friendship> existing = friendshipRepository.findFriendshipBetween(u1.getUid(), u2.getUid());
            if (existing.isEmpty()) {
                Friendship friendship = new Friendship();
                friendship.setRequester(u1);
                friendship.setAddressee(u2);
                friendship.setStatus("ACCEPTED");
                friendshipRepository.save(friendship);
                System.out.println("Created friendship between " + u1.getNickname() + " and " + u2.getNickname());
            } else {
                // Ensure status is ACCEPTED
                Friendship f = existing.get();
                if (!"ACCEPTED".equals(f.getStatus())) {
                    f.setStatus("ACCEPTED");
                    friendshipRepository.save(f);
                    System.out.println("Updated friendship status to ACCEPTED between " + u1.getNickname() + " and "
                            + u2.getNickname());
                }
            }
        } else {
            System.out.println("Could not find users for friendship by nickname: " + nickname1 + ", " + nickname2);
        }
    }
}
