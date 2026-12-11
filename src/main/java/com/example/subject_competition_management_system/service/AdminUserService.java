package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.config.ExpertTagCatalog;
import com.example.subject_competition_management_system.dto.admin.UserCreateRequest;
import com.example.subject_competition_management_system.dto.admin.UserResponse;
import com.example.subject_competition_management_system.dto.admin.UserUpdateRequest;
import com.example.subject_competition_management_system.dto.tag.ProfileTagsUpdateRequest;
import com.example.subject_competition_management_system.dto.tag.ReviewDomainsUpdateRequest;
import com.example.subject_competition_management_system.dto.tag.TagLiteDto;
import com.example.subject_competition_management_system.dto.tag.UserTagProfileDto;
import com.example.subject_competition_management_system.entity.ExpertTag;
import com.example.subject_competition_management_system.entity.Role;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.entity.UserProfile;
import com.example.subject_competition_management_system.repository.RoleRepository;
import com.example.subject_competition_management_system.repository.UserProfileRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.repository.DepartmentRepository;
import com.example.subject_competition_management_system.repository.ExpertTagRepository;
import com.example.subject_competition_management_system.utils.AvatarUtils;

import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.lang.NonNull;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import org.springframework.web.multipart.MultipartFile;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AdminUserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private ExpertTagRepository expertTagRepository;

    @Autowired
    private com.example.subject_competition_management_system.repository.UserExpertTagRepository userExpertTagRepository;

    @Autowired
    private PasswordEncoder encoder;

    @Autowired
    private AuditLogService auditLogService;

    @Autowired
    private UnifiedTagService unifiedTagService;

    @Transactional
    public String importUsers(MultipartFile file, String operatorIp, String operatorName) {
        if (file.isEmpty()) {
            throw new RuntimeException("文件为空");
        }

        int successCount = 0;
        int failCount = 0;
        List<String> errors = new ArrayList<>();

        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            boolean isFirstLine = true;
            while ((line = br.readLine()) != null) {
                if (isFirstLine) {
                    isFirstLine = false;
                    // Check if header exists and skip it if it looks like a header
                    if (line.toLowerCase().contains("uid") || line.toLowerCase().contains("用户uid")) {
                        continue;
                    }
                }

                String[] data = line.split(",");
                if (data.length < 2) { // At least uid and password
                    failCount++;
                    errors.add("行格式错误 (至少需UID,密码): " + line);
                    continue;
                }

                String uid = data[0].trim();
                String password = data[1].trim();
                String email = data.length > 2 ? data[2].trim() : null;
                String nickname = data.length > 3 ? data[3].trim() : null;
                String roleCode = data.length > 4 ? data[4].trim() : "ROLE_STUDENT";

                if (userRepository.existsByUid(uid)) {
                    failCount++;
                    errors.add("用户UID已存在: " + uid);
                    continue;
                }

                try {
                    User user = new User();
                    user.setUid(uid);
                    user.setPassword(encoder.encode(password));
                    user.setEmail(email);
                    user.setNickname(nickname);
                    // Set phone if provided in CSV (6th column)
                    if (data.length > 5) {
                        user.setPhone(data[5].trim());
                    }
                    user.setEnabled(true);

                    Set<Role> roles = new HashSet<>();
                    Role role = roleRepository.findByRoleCode(roleCode)
                            .orElse(roleRepository.findByRoleCode("ROLE_STUDENT").orElse(null));

                    if (role != null) {
                        roles.add(role);
                    }
                    user.setRoles(roles);

                    String hexColor = AvatarUtils.getColorByRole(java.util.Collections.singletonList(roleCode));
                    String avatarName = AvatarUtils.resolveAvatarName(null, user.getNickname(), user.getUid(),
                            java.util.Collections.singletonList(roleCode));
                    user.setAvatar(AvatarUtils.generateDefaultAvatar(avatarName, hexColor));

                    userRepository.save(user);
                    successCount++;
                } catch (Exception e) {
                    failCount++;
                    errors.add("保存失败 " + uid + ": " + e.getMessage());
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("文件处理失败: " + e.getMessage());
        }

        auditLogService.log(operatorName, "IMPORT_USERS", "Bulk UID Import",
                String.format("Imported %d users, Failed %d", successCount, failCount), operatorIp);

        StringBuilder result = new StringBuilder();
        result.append("导入完成. 成功: ").append(successCount).append(", 失败: ").append(failCount);
        if (!errors.isEmpty()) {
            result.append(". 详情: ").append(String.join("; ", errors));
        }
        return result.toString();
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> getUsers(String uid, String role, Integer status, @NonNull Pageable pageable) {
        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (StringUtils.hasText(uid)) {
                predicates.add(cb.like(root.get("uid"), "%" + uid + "%"));
            }

            if (StringUtils.hasText(role)) {
                predicates.add(cb.equal(root.join("roles").get("roleCode"), role));
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("enabled"), status == 1));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<User> users = userRepository.findAll(spec, pageable);
        return users.map(this::mapToResponse);
    }

    @Transactional
    public UserResponse createUser(UserCreateRequest request, String operatorIp, String operatorName) {
        if (userRepository.existsByUid(request.getUid())) {
            throw new RuntimeException("错误: 用户UID已存在!");
        }

        if (request.getEmail() != null && userRepository.existsByEmail(request.getEmail())) {
            throw new RuntimeException("错误: 邮箱已存在!");
        }

        User user = new User();
        user.setUid(request.getUid());
        user.setPassword(encoder.encode(request.getPassword()));
        user.setEmail(request.getEmail());
        user.setPhone(request.getPhone());
        user.setNickname(request.getNickname());
        user.setEnabled(true); // Default active

        Set<String> strRoles = request.getRoles();
        Set<Role> roles = new HashSet<>();

        if (strRoles == null || strRoles.isEmpty()) {
            Role userRole = roleRepository.findByRoleCode("ROLE_STUDENT")
                    .orElseThrow(() -> new RuntimeException("错误: 角色未找到."));
            roles.add(userRole);
        } else {
            strRoles.forEach(role -> {
                Role adminRole = roleRepository.findByRoleCode(role)
                        .orElseThrow(() -> new RuntimeException("错误: 角色未找到: " + role));
                roles.add(adminRole);
            });
        }

        user.setRoles(roles);
        String hexColor = AvatarUtils.getColorByRole(request.getRoles());
        String avatarName = AvatarUtils.resolveAvatarName(request.getRealName(), user.getNickname(), user.getUid(), request.getRoles());
        user.setAvatar(AvatarUtils.generateDefaultAvatar(avatarName, hexColor));
        User savedUser = userRepository.save(user);

        // Create UserProfile if profile fields are present
        if (StringUtils.hasText(request.getRealName()) ||
                request.getDepartmentId() != null ||
                StringUtils.hasText(request.getMajor()) ||
                StringUtils.hasText(request.getTitle())) {

            UserProfile profile = new UserProfile();
            profile.setUser(savedUser);
            profile.setRealName(request.getRealName());

            // 核心逻辑：根据角色分配院系和专业
            boolean isTeacher = strRoles != null && strRoles.contains("ROLE_TEACHER");
            boolean isStudent = strRoles != null && strRoles.contains("ROLE_STUDENT");

            if (isStudent && !StringUtils.hasText(request.getMajor())) {
                throw new RuntimeException("错误: 学生必须填写专业信息");
            }

            // 教师不填专业，学生必填
            profile.setMajor(isTeacher ? null : request.getMajor());
            profile.setTitle(request.getTitle());

            // Handle Department
            if (request.getDepartmentId() != null) {
                departmentRepository.findById(Objects.requireNonNull(request.getDepartmentId())).ifPresent(profile::setDepartment);
            }
            userProfileRepository.save(profile);

        }

        syncUnifiedTags(savedUser.getUid(), request.getRoles(), request.getSelectedCapabilityIds(), request.getReviewDomainIds(), request.getExpertTagIds());

        auditLogService.log(operatorName, "CREATE_USER", savedUser.getUid(), "Created user: " + savedUser.getUid(),
                operatorIp);

        return mapToResponse(savedUser);
    }

    @Transactional
    public UserResponse updateUser(String uid, UserUpdateRequest request, String operatorIp, String operatorName) {
        User user = userRepository.findByUid(uid)
                .orElseThrow(() -> new RuntimeException("用户未找到"));

        if (request.getEmail() != null && !request.getEmail().equals(user.getEmail())) {
            if (userRepository.existsByEmail(request.getEmail())) {
                throw new RuntimeException("错误: 邮箱已存在!");
            }
            user.setEmail(request.getEmail());
        }

        if (request.getPhone() != null)
            user.setPhone(request.getPhone());
        // 昵称不允许修改，移除管理员修改昵称的逻辑
        if (request.getStatus() != null)
            user.setEnabled(request.getStatus() == 1);

        if (request.getRoles() != null && !request.getRoles().isEmpty()) {
            Set<Role> roles = new HashSet<>();
            request.getRoles().forEach(role -> {
                Role r = roleRepository.findByRoleCode(role)
                        .orElseThrow(() -> new RuntimeException("错误: 角色未找到: " + role));
                roles.add(r);
            });
            user.setRoles(roles);
        }

        // Update UserProfile if fields are present
        if (StringUtils.hasText(request.getRealName()) ||
                request.getDepartmentId() != null ||
                StringUtils.hasText(request.getMajor()) ||
                StringUtils.hasText(request.getTitle())) {

            UserProfile profile = userProfileRepository.findByUserId(user.getUid())
                    .orElse(new UserProfile());

            if (profile.getUser() == null) {
                profile.setUser(user);
            }

            if (request.getRealName() != null)
                profile.setRealName(request.getRealName());

            // 核心逻辑：根据当前/新角色更新专业
            Set<String> currentRoleCodes = user.getRoles().stream()
                    .map(Role::getRoleCode).collect(Collectors.toSet());
            boolean isTeacher = currentRoleCodes.contains("ROLE_TEACHER");

            if (isTeacher) {
                profile.setMajor(null); // 教师清空专业
            } else if (request.getMajor() != null) {
                profile.setMajor(request.getMajor());
            }

            if (request.getTitle() != null)
                profile.setTitle(request.getTitle());

            // Handle Department
            if (request.getDepartmentId() != null) {
                departmentRepository.findById(Objects.requireNonNull(request.getDepartmentId())).ifPresent(profile::setDepartment);
            }
            userProfileRepository.save(profile);

        }

        syncUnifiedTags(user.getUid(), user.getRoles().stream().map(Role::getRoleCode).collect(Collectors.toSet()),
                request.getSelectedCapabilityIds(), request.getReviewDomainIds(), request.getExpertTagIds());

        if (!AvatarUtils.isStoredUploadAvatar(user.getAvatar())) {
            String realName = userProfileRepository.findByUserId(user.getUid())
                    .map(UserProfile::getRealName)
                    .orElse(request.getRealName());
            String hexColor = AvatarUtils.getColorByRole(user.getRoles().stream()
                    .map(Role::getRoleCode).collect(Collectors.toSet()));
            String avatarName = AvatarUtils.resolveAvatarName(
                    realName,
                    user.getNickname(),
                    user.getUid(),
                    user.getRoles().stream().map(Role::getRoleCode).collect(Collectors.toSet()));
            user.setAvatar(AvatarUtils.generateDefaultAvatar(avatarName, hexColor));
        }

        User updatedUser = userRepository.save(user);

        auditLogService.log(operatorName, "UPDATE_USER", updatedUser.getUid(), "Updated user details", operatorIp);

        return mapToResponse(updatedUser);
    }

    @Transactional
    public void deleteUser(String uid, String operatorIp, String operatorName) {
        User user = userRepository.findByUid(uid)
                .orElseThrow(() -> new RuntimeException("用户未找到"));

        // Soft delete implementation: set status to 0 (Disabled) or -1 (Deleted)
        // Here we assume soft delete means setting status to 0 or similar, or we can
        // actually delete if hard delete is requested.
        // User requested "Soft and Hard delete modes". For now, let's implement soft
        // delete by default or maybe strict delete.
        // Let's implement Soft Delete as status=0 and maybe a flag?
        // Actually, the requirement says "Soft and Hard delete".
        // Let's implement hard delete for now as standard DELETE, and soft delete as
        // UPDATE status.
        // But the frontend usually calls DELETE.
        // Let's check the requirement: "提供软删除和硬删除两种模式"
        // I will implement a method that takes a flag or just hard delete for now if I
        // call repository.delete.

        // For this implementation, I'll do a soft delete (status = 0) if it's active,
        // or hard delete?
        // Let's just do hard delete for simplicity or soft delete (status -1).
        // Let's assume deleteUser means soft delete (enabled=false) for safety.

        user.setEnabled(false); // Disabled
        userRepository.save(user);

        auditLogService.log(operatorName, "DELETE_USER", user.getUid(), "Soft deleted user (enabled=false)",
                operatorIp);
    }

    @Transactional
    public void hardDeleteUser(String uid, String operatorIp, String operatorName) {
        User user = userRepository.findByUid(uid)
                .orElseThrow(() -> new RuntimeException("用户未找到"));
        if (user != null) {
            userRepository.delete(user);
        }
        auditLogService.log(operatorName, "HARD_DELETE_USER", uid, "Hard deleted user", operatorIp);
    }

    @Transactional
    public void resetPassword(String uid, String newPassword, String operatorIp, String operatorName) {
        User user = userRepository.findByUid(uid)
                .orElseThrow(() -> new RuntimeException("用户未找到"));

        user.setPassword(encoder.encode(newPassword));
        userRepository.save(user);

        auditLogService.log(operatorName, "RESET_PASSWORD", user.getUid(), "Reset password", operatorIp);
    }

    private List<ExpertTag> resolveDomainTags(Collection<Long> expertTagIds) {
        return expertTagRepository.findAllById(Objects.requireNonNull(expertTagIds)).stream()
                .filter(tag -> ExpertTagCatalog.DOMAIN_GROUP.equals(tag.getGroupName()))
                .toList();
    }

    private UserResponse mapToResponse(@NonNull User user) {
        UserResponse response = new UserResponse();
        BeanUtils.copyProperties(user, response);
        response.setRoles(user.getRoles().stream().map(Role::getRoleCode).collect(Collectors.toSet()));
        response.setStatus(user.isEnabled() ? 1 : 0);

        // Fetch profile
        userProfileRepository.findByUserId(user.getUid()).ifPresent(profile -> {
            response.setRealName(profile.getRealName());
            response.setMajor(profile.getMajor());
            response.setTitle(profile.getTitle());
            response.setSkillTags(profile.getUserExpertTags().stream().map(ut -> ut.getExpertTag().getName()).collect(Collectors.toList()));

            if (profile.getDepartment() != null) {
                response.setDepartmentId(profile.getDepartment().getId());
                response.setDepartmentName(profile.getDepartment().getName());
            }

            if (profile.getUserExpertTags() != null) {
                response.setExpertTags(profile.getUserExpertTags().stream().map(ut -> {
                    java.util.Map<String, Object> map = new java.util.HashMap<>();
                    map.put("id", ut.getExpertTag().getId());
                    map.put("name", ut.getExpertTag().getName());
                    return map;
                }).collect(Collectors.toList()));
            }
        });

        UserTagProfileDto tagProfile = unifiedTagService.getUserTagProfile(user.getUid());
        response.setSelectedCapabilities(tagProfile.getSelectedCapabilities());
        response.setReviewDomains(tagProfile.getReviewDomains());
        if ((response.getSkillTags() == null || response.getSkillTags().isEmpty()) && tagProfile.getSelectedCapabilities() != null) {
            response.setSkillTags(tagProfile.getSelectedCapabilities().stream().map(TagLiteDto::getName).collect(Collectors.toList()));
        }
        if ((response.getExpertTags() == null || response.getExpertTags().isEmpty()) && tagProfile.getReviewDomains() != null) {
            response.setExpertTags(tagProfile.getReviewDomains().stream().map(tag -> {
                java.util.Map<String, Object> map = new java.util.HashMap<>();
                map.put("id", tag.getId());
                map.put("name", tag.getName());
                return map;
            }).collect(Collectors.toList()));
        }

        return response;
    }

    private void syncUnifiedTags(
            String userId,
            Set<String> roleCodes,
            Set<Long> selectedCapabilityIds,
            Set<Long> reviewDomainIds,
            Set<Long> legacyExpertTagIds
    ) {
        Set<String> roles = roleCodes != null ? roleCodes : Set.of();
        boolean isStudent = roles.contains("ROLE_STUDENT");
        boolean isReviewer = roles.contains("ROLE_TEACHER") || roles.contains("ROLE_EXPERT") || roles.contains("ROLE_ADMIN") || roles.contains("ROLE_DEPT_ADMIN");

        if (isStudent && selectedCapabilityIds != null) {
            ProfileTagsUpdateRequest request = new ProfileTagsUpdateRequest();
            request.setSelectedCapabilityIds(new ArrayList<>(selectedCapabilityIds));
            unifiedTagService.updateProfileTags(userId, request);
        }

        if (isReviewer && (reviewDomainIds != null || legacyExpertTagIds != null)) {
            ReviewDomainsUpdateRequest request = new ReviewDomainsUpdateRequest();
            Set<Long> domainIds = reviewDomainIds != null ? reviewDomainIds : legacyExpertTagIds;
            request.setReviewDomainIds(new ArrayList<>(domainIds));
            unifiedTagService.updateReviewDomains(userId, request);
        }
    }
}
