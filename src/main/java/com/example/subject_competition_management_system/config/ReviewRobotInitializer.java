package com.example.subject_competition_management_system.config;

import com.example.subject_competition_management_system.entity.Role;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.entity.UserProfile;
import com.example.subject_competition_management_system.repository.RoleRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.repository.UserProfileRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;
import java.util.Optional;

@Component
@org.springframework.core.annotation.Order(2)
@ConditionalOnProperty(prefix = "app.seed", name = "startup-enabled", havingValue = "true")
public class ReviewRobotInitializer implements CommandLineRunner {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private PasswordEncoder encoder;

    public static final String ROBOT_UID = "9999999999";
    public static final String ROBOT_NICKNAME = "评审机器人";

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        System.out.println(">>> [ReviewRobotInitializer] Starting robot account initialization...");
        
        // 1. 确保 ROLE_EXPERT 角色存在
        Role expertRole = roleRepository.findByRoleCode("ROLE_EXPERT").orElseGet(() -> {
            Role role = new Role();
            role.setRoleCode("ROLE_EXPERT");
            role.setRoleName("评审专家");
            role.setDescription("系统自动评分机器人专属专家角色");
            return roleRepository.save(role);
        });

        // 2. 检查并创建机器人账号
        User robot;
        Optional<User> existingUser = userRepository.findByUid(ROBOT_UID);
        if (existingUser.isEmpty()) {
            robot = new User();
            robot.setUid(ROBOT_UID);
            robot.setNickname(ROBOT_NICKNAME);
            robot.setPassword(encoder.encode("robot_password_123456"));
            robot.setEnabled(true);
            System.out.println(">>> [ReviewRobotInitializer] Creating new robot user...");
        } else {
            robot = existingUser.get();
            System.out.println(">>> [ReviewRobotInitializer] Updating existing robot user...");
        }

        // 强制设置机器人专属头像：显示“评审”二字，背景为深蓝色
        robot.setAvatar("https://api.dicebear.com/7.x/initials/svg?seed=%E8%AF%84%E5%AE%A1&backgroundColor=1e3a8a&fontSize=40&scale=80");

        Set<Role> roles = new HashSet<>(robot.getRoles());
        roles.add(expertRole);
        robot.setRoles(roles);

        robot = userRepository.save(robot);

        // 3. 检查并创建机器人个人资料 (UserProfile)
        if (!userProfileRepository.existsById(ROBOT_UID)) {
            UserProfile profile = new UserProfile();
            profile.setUser(robot);
            profile.setRealName(ROBOT_NICKNAME);
            profile.setTitle("AI 评审专家");
            profile.setIntroduction("我是系统内置的 AI 评审机器人，负责对已结束或进入评审阶段的竞赛作品进行自动化打分。");
            userProfileRepository.save(profile);
            System.out.println(">>> [ReviewRobotInitializer] Robot UserProfile created.");
        } else {
            userProfileRepository.findByUserId(ROBOT_UID).ifPresent(profile -> {
                profile.setTitle("AI 评审专家");
                userProfileRepository.save(profile);
            });
            System.out.println(">>> [ReviewRobotInitializer] Robot UserProfile already exists.");
        }

        System.out.println(">>> [ReviewRobotInitializer] Robot initialization completed successfully. UID: " + ROBOT_UID);
    }
}
