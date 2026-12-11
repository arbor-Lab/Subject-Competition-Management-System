package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.config.ExpertTagCatalog;
import com.example.subject_competition_management_system.dto.user.ChangePasswordRequest;
import com.example.subject_competition_management_system.dto.user.UpdateProfileRequest;
import com.example.subject_competition_management_system.dto.user.UserProfileResponse;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.entity.UserProfile;
import com.example.subject_competition_management_system.entity.Department;
import com.example.subject_competition_management_system.entity.ExpertTag;
import com.example.subject_competition_management_system.entity.UserAward;
import com.example.subject_competition_management_system.entity.UserExpertTag;
import com.example.subject_competition_management_system.repository.DepartmentRepository;
import com.example.subject_competition_management_system.repository.ExpertTagRepository;
import com.example.subject_competition_management_system.repository.UserAwardRepository;
import com.example.subject_competition_management_system.repository.UserExpertTagRepository;
import com.example.subject_competition_management_system.repository.UserProfileRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import com.example.subject_competition_management_system.utils.AvatarUtils;
import com.example.subject_competition_management_system.utils.UserNameUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class UserService {
    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private UserAwardRepository userAwardRepository;

    @Autowired
    private UserExpertTagRepository userExpertTagRepository;

    @Autowired
    private ExpertTagRepository expertTagRepository;

    @Autowired
    private RecommendationService recommendationService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UnifiedTagService unifiedTagService;

    public User getUserByUid(String uid) {
        return userRepository.findByUid(uid)
                .orElseThrow(() -> new RuntimeException("用户不存在 (UID: " + uid + ")"));
    }

    public User getUserById(String id) {
        return getUserByUid(id);
    }

    @Transactional(readOnly = true)
    public UserProfile getUserProfile(String userId) {
        return userProfileRepository.findByUserId(userId).orElse(null);
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getUserProfileResponse(String userId) {
        User user = getUserById(userId);
        UserProfile profile = getUserProfile(userId);

        UserProfileResponse response = new UserProfileResponse(
                user.getUid(),
                user.getEmail(),
                UserNameUtils.resolveDisplayName(
                        profile != null ? profile.getRealName() : null,
                        user.getNickname(),
                        user.getUid(),
                        user.getRoles().stream().map(role -> role.getRoleCode()).collect(Collectors.toSet())),
                profile != null ? profile.getRealName() : null,
                user.getAvatar(),
                user.getPhone(),
                user.getRoles().stream().map(role -> role.getRoleCode()).collect(Collectors.toSet()),
                profile != null ? profile.getIntroduction() : null,
                profile != null ? profile.getCollege() : null,
                profile != null ? profile.getMajor() : null,
                profile != null ? profile.getTitle() : null,
                profile != null ? profile.getUserExpertTags().stream().map(ut -> ut.getExpertTag().getName()).collect(Collectors.toList()) : null,
                profile != null ? profile.getAwards().stream().map(UserAward::getAwardName).collect(Collectors.toList()) : null);

        if (profile != null) {
            recommendationService.populateSkillProfile(
                userId, 
                profile, 
                response::setSkillLevels,
                response::setSkillXP,
                response::setEndorsements,
                response::setVerifiedTags,
                response::setRecommendedTags
            );
        }

        response.setTagProfile(unifiedTagService.getUserTagProfile(userId));
        if ((response.getSkillTags() == null || response.getSkillTags().isEmpty()) && response.getTagProfile() != null) {
            response.setSkillTags(response.getTagProfile().getSelectedCapabilities().stream()
                    .map(com.example.subject_competition_management_system.dto.tag.TagLiteDto::getName)
                    .collect(Collectors.toList()));
        }
        if ((response.getVerifiedTags() == null || response.getVerifiedTags().isEmpty()) && response.getTagProfile() != null) {
            response.setVerifiedTags(response.getTagProfile().getFacts().stream()
                    .filter(fact -> Boolean.TRUE.equals(fact.getVerified()) && fact.getTag() != null && fact.getTag().getName() != null)
                    .map(fact -> fact.getTag().getName().toLowerCase(Locale.ROOT))
                    .collect(Collectors.toCollection(LinkedHashSet::new)));
        }
        if ((response.getRecommendedTags() == null || response.getRecommendedTags().isEmpty()) && response.getTagProfile() != null) {
            response.setRecommendedTags(response.getTagProfile().getRecommendedCapabilities().stream()
                    .map(com.example.subject_competition_management_system.dto.tag.TagLiteDto::getName)
                    .collect(Collectors.toList()));
        }

        return response;
    }

    @Transactional
    public User updateProfile(String userId, UpdateProfileRequest request) {
        User user = getUserByUid(userId);
        UserProfile profile = userProfileRepository.findByUserId(userId).orElse(null);

        if (request.getEmail() != null && !request.getEmail().equals(user.getEmail())) {
            if (userRepository.existsByEmail(request.getEmail())) {
                throw new RuntimeException("错误: 邮箱已存在!");
            }
            user.setEmail(request.getEmail());
        }

        if (request.getPhone() != null) {
            user.setPhone(request.getPhone());
        }

        // 昵称不允许修改，移除原有昵称更新及头像重生成逻辑

        // 同步更新默认头像，确保应用最新的 AvatarUtils 逻辑和角色背景色
        if (AvatarUtils.shouldGenerateDefaultAvatar(user.getAvatar())) {
            String hexColor = AvatarUtils.getColorByRole(user.getRoles().stream()
                    .map(r -> r.getRoleCode()).collect(Collectors.toSet()));
            String avatarName = AvatarUtils.resolveAvatarName(
                    profile != null ? profile.getRealName() : null,
                    user.getNickname(),
                    user.getUid(),
                    user.getRoles().stream().map(r -> r.getRoleCode()).collect(Collectors.toSet()));
            user.setAvatar(AvatarUtils.generateDefaultAvatar(avatarName, hexColor));
        }

        // 如果提供了明确的新头像 URL，则优先使用；旧的错误默认头像不再写回数据库
        if (request.getAvatar() != null && !request.getAvatar().isBlank()
                && !AvatarUtils.shouldGenerateDefaultAvatar(request.getAvatar())) {
            user.setAvatar(request.getAvatar());
        }

        user = userRepository.save(user);

        // Update UserProfile
        profile = profile != null ? profile : new UserProfile();
        if (profile.getUserId() == null) {
            profile.setUserId(userId);
            profile.setUser(user);
        }

        if (request.getIntroduction() != null) {
            profile.setIntroduction(request.getIntroduction());
        }

        if (request.getDepartmentId() != null) {
            Department department = departmentRepository.findById(request.getDepartmentId())
                    .orElseThrow(() -> new RuntimeException("院系不存在"));
            profile.setDepartment(department);
        }

        if (request.getMajor() != null) {
            profile.setMajor(request.getMajor());
        }

        if (request.getTitle() != null) {
            profile.setTitle(request.getTitle());
        }

        userProfileRepository.save(profile);

        if (request.getSkillTags() != null) {
            syncSkillTags(user, request.getSkillTags());
        }

        if (request.getAwardsHistory() != null) {
            userAwardRepository.deleteByUserUid(userId);

            List<UserAward> awardsToSave = new ArrayList<>();
            for (String awardName : new LinkedHashSet<>(request.getAwardsHistory())) {
                if (awardName == null || awardName.isBlank()) {
                    continue;
                }
                UserAward award = new UserAward();
                award.setUser(user);
                award.setAwardName(awardName.trim());
                awardsToSave.add(award);
            }
            userAwardRepository.saveAll(awardsToSave);
        }

        return user;
    }

    private void syncSkillTags(User user, List<String> requestedSkillTags) {
        Map<String, UserExpertTag> existingTagsByName = userExpertTagRepository.findByUserUid(user.getUid()).stream()
                .filter(ut -> ut.getExpertTag() != null && ut.getExpertTag().getName() != null)
                .collect(Collectors.toMap(
                        ut -> ut.getExpertTag().getName().trim().toLowerCase(Locale.ROOT),
                        ut -> ut,
                        (left, right) -> left,
                        LinkedHashMap::new));

        Map<String, String> normalizedRequestedTags = new LinkedHashMap<>();
        for (String skillTag : requestedSkillTags) {
            if (skillTag == null) {
                continue;
            }
            String trimmedTag = skillTag.trim();
            if (trimmedTag.isEmpty()) {
                continue;
            }
            normalizedRequestedTags.putIfAbsent(trimmedTag.toLowerCase(Locale.ROOT), trimmedTag);
        }

        List<Long> tagIdsToDelete = existingTagsByName.entrySet().stream()
                .filter(entry -> !normalizedRequestedTags.containsKey(entry.getKey()))
                .map(entry -> entry.getValue().getExpertTag().getId())
                .toList();
        if (!tagIdsToDelete.isEmpty()) {
            userExpertTagRepository.deleteByUserUidAndExpertTagIds(user.getUid(), tagIdsToDelete);
        }

        for (String normalizedTag : normalizedRequestedTags.keySet()) {
            if (existingTagsByName.containsKey(normalizedTag)) {
                continue;
            }

            String displayName = normalizedRequestedTags.get(normalizedTag);
            ExpertTag expertTag = expertTagRepository.findByNameIgnoreCase(displayName)
                    .map(existingTag -> {
                        if (existingTag.getGroupName() == null) {
                            existingTag.setGroupName(ExpertTagCatalog.SKILL_GROUP);
                            return expertTagRepository.save(existingTag);
                        }
                        return existingTag;
                    })
                    .orElseGet(() -> {
                        ExpertTag createdTag = new ExpertTag();
                        createdTag.setName(displayName);
                        createdTag.setGroupName(ExpertTagCatalog.SKILL_GROUP);
                        return expertTagRepository.save(createdTag);
                    });

            userExpertTagRepository.insertUserExpertTag(user.getUid(), expertTag.getId());
        }
    }

    @Transactional
    public void changePassword(String userId, ChangePasswordRequest request) {
        User user = getUserByUid(userId);

        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new RuntimeException("错误: 原密码不正确!");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }
}
