package com.example.subject_competition_management_system.config;

import com.example.subject_competition_management_system.entity.Role;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.repository.RoleRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

/**
 * 初始化系统智能助手账号
 * 该账号用于作为网站的智能向导和助手，处理用户咨询。
 */
@Component
@org.springframework.core.annotation.Order(3)
@ConditionalOnProperty(prefix = "app.seed", name = "startup-enabled", havingValue = "true")
public class SystemAssistantInitializer implements CommandLineRunner {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder encoder;

    public static final String ASSISTANT_UID = "SYS_AST_99";
    public static final String ASSISTANT_NICKNAME = "系统智能助手";

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        if (!userRepository.existsByUid(ASSISTANT_UID)) {
            User assistant = new User();
            assistant.setUid(ASSISTANT_UID);
            assistant.setNickname(ASSISTANT_NICKNAME);
            // 设置一个随机复杂的密码，系统助手不通过正常登录
            assistant.setPassword(encoder.encode("system_assistant_secure_password_789"));
            assistant.setEnabled(true);
            assistant.setAvatar("https://api.dicebear.com/7.x/bottts/svg?seed=assistant&backgroundColor=b6e3f4");

            Set<Role> roles = new HashSet<>();
            roleRepository.findByRoleCode("ROLE_ADMIN").ifPresent(roles::add);
            assistant.setRoles(roles);

            userRepository.save(assistant);
            System.out.println(">>> [SystemAssistantInitializer] System Assistant user created.");
        } else {
            System.out.println(">>> [SystemAssistantInitializer] System Assistant user already exists.");
        }
    }
}
