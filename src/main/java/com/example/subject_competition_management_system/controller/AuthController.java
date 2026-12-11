package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.request.LoginRequest;
import com.example.subject_competition_management_system.dto.request.SignupRequest;
import com.example.subject_competition_management_system.dto.response.JwtResponse;
import com.example.subject_competition_management_system.dto.response.MessageResponse;
import com.example.subject_competition_management_system.entity.Role;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.repository.RoleRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.security.jwt.JwtUtils;
import com.example.subject_competition_management_system.security.services.UserDetailsImpl;
import com.example.subject_competition_management_system.utils.AvatarUtils;
import com.example.subject_competition_management_system.utils.UserNameUtils;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    @Autowired
    AuthenticationManager authenticationManager;

    @Autowired
    UserRepository userRepository;

    @Autowired
    RoleRepository roleRepository;

    @Autowired
    JwtUtils jwtUtils;

    @Autowired
    PasswordEncoder passwordEncoder;

    @PostMapping("/signin")
    public ResponseEntity<?> authenticateUser(@Valid @RequestBody LoginRequest loginRequest) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(loginRequest.getUid(), loginRequest.getPassword()));

            SecurityContextHolder.getContext().setAuthentication(authentication);
            String jwt = jwtUtils.generateJwtToken(authentication);

            UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();

            try {
                // 登录时间属于附加信息，不应阻断登录主流程。
                userRepository.findByUid(userDetails.getUid()).ifPresent(user -> {
                    user.setLastLoginTime(java.time.LocalDateTime.now());
                    userRepository.save(user);
                });
            } catch (Exception ex) {
                log.warn("更新最后登录时间失败, uid={}", userDetails.getUid(), ex);
            }

            List<String> roles = userDetails.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .collect(Collectors.toList());

            String displayName = userDetails.getNickname();
            try {
                displayName = userRepository.findWithProfileByUid(userDetails.getUid())
                        .map(UserNameUtils::resolveDisplayName)
                        .orElse(userDetails.getNickname());
            } catch (Exception ex) {
                log.warn("解析登录展示名失败, uid={}", userDetails.getUid(), ex);
            }

            return ResponseEntity.ok(new JwtResponse(jwt,
                    userDetails.getUid(),
                    userDetails.getEmail(),
                    displayName,
                    userDetails.getAvatar(),
                    roles));
        } catch (org.springframework.security.core.AuthenticationException e) {
            return ResponseEntity.status(401).body(new MessageResponse("错误: UID或密码错误!"));
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body(new MessageResponse("服务器内部错误: " + e.getMessage()));
        }
    }

    @PostMapping("/signup")
    @Transactional
    public ResponseEntity<?> registerUser(@Valid @RequestBody SignupRequest signUpRequest) {
        if (userRepository.existsByUid(signUpRequest.getUid())) {
            return ResponseEntity.badRequest().body(new MessageResponse("错误: UID已存在!"));
        }

        if (userRepository.existsByEmail(signUpRequest.getEmail())) {
            return ResponseEntity.badRequest().body(new MessageResponse("错误: 邮箱已存在!"));
        }

        try {
            User user = new User();
            user.setUid(signUpRequest.getUid());
            user.setEmail(signUpRequest.getEmail());
            user.setPassword(passwordEncoder.encode(signUpRequest.getPassword()));
            user.setEnabled(true);
            user.setNickname(signUpRequest.getUid());
            user.setRoles(resolveSignupRoles(signUpRequest.getRole()));
            user.setAvatar(AvatarUtils.generateDefaultAvatar(
                    user.getNickname(),
                    AvatarUtils.getColorByRole(user.getRoles().stream().map(Role::getRoleCode).toList())));

            userRepository.save(user);
            return ResponseEntity.ok(new MessageResponse("用户注册成功!"));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(new MessageResponse(ex.getMessage()));
        }
    }

    private Set<Role> resolveSignupRoles(Set<String> requestedRoles) {
        LinkedHashSet<String> normalizedRoleCodes = new LinkedHashSet<>();
        if (requestedRoles == null || requestedRoles.isEmpty()) {
            normalizedRoleCodes.add("ROLE_STUDENT");
        } else {
            for (String role : requestedRoles) {
                normalizedRoleCodes.add(normalizeSignupRole(role));
            }
        }

        if (normalizedRoleCodes.contains("ROLE_ADMIN") || normalizedRoleCodes.contains("ROLE_DEPT_ADMIN")) {
            throw new IllegalArgumentException("错误: 不允许自助注册管理员账号!");
        }

        return normalizedRoleCodes.stream()
                .map(roleCode -> roleRepository.findByRoleCode(roleCode)
                        .orElseThrow(() -> new IllegalArgumentException("错误: 角色未找到: " + roleCode)))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private String normalizeSignupRole(String role) {
        if (role == null || role.isBlank()) {
            return "ROLE_STUDENT";
        }

        String normalized = role.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "USER", "STUDENT", "ROLE_STUDENT" -> "ROLE_STUDENT";
            case "TEACHER", "ROLE_TEACHER" -> "ROLE_TEACHER";
            case "EXPERT", "ROLE_EXPERT" -> "ROLE_EXPERT";
            case "ADMIN", "ROLE_ADMIN" -> "ROLE_ADMIN";
            case "DEPT_ADMIN", "ROLE_DEPT_ADMIN" -> "ROLE_DEPT_ADMIN";
            default -> throw new IllegalArgumentException("错误: 不支持的角色类型: " + role);
        };
    }
}
