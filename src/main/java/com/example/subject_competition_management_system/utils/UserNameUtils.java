package com.example.subject_competition_management_system.utils;

import com.example.subject_competition_management_system.entity.Role;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.entity.UserProfile;

import java.util.Collection;
import java.util.Collections;
import java.util.Set;
import java.util.stream.Collectors;

public class UserNameUtils {
    public static final String REVIEW_ROBOT_UID = "9999999999";
    public static final String SYSTEM_ASSISTANT_UID = "SYS_AST_99";

    public static boolean isSystemUser(String uid) {
        return REVIEW_ROBOT_UID.equals(uid) || SYSTEM_ASSISTANT_UID.equals(uid);
    }

    public static boolean isAdmin(Collection<String> roles) {
        return roles != null && (roles.contains("ROLE_ADMIN") || roles.contains("ROLE_DEPT_ADMIN"));
    }

    public static Set<String> roleCodes(User user) {
        if (user == null || user.getRoles() == null) {
            return Collections.emptySet();
        }
        return user.getRoles().stream().map(Role::getRoleCode).collect(Collectors.toSet());
    }

    public static String resolveDisplayName(String realName, String nickname, String uid, Collection<String> roles) {
        if (!isAdmin(roles) && !isSystemUser(uid) && realName != null && !realName.trim().isEmpty()) {
            return realName.trim();
        }
        if (nickname != null && !nickname.trim().isEmpty()) {
            return nickname.trim();
        }
        if (realName != null && !realName.trim().isEmpty()) {
            return realName.trim();
        }
        if (uid != null && !uid.trim().isEmpty()) {
            return uid.trim();
        }
        return "User";
    }

    public static String resolveDisplayName(User user) {
        if (user == null) {
            return "User";
        }
        UserProfile profile = user.getProfile();
        String realName = profile != null ? profile.getRealName() : null;
        return resolveDisplayName(realName, user.getNickname(), user.getUid(), roleCodes(user));
    }

    public static String resolveAvatarName(String realName, String nickname, String uid, Collection<String> roles) {
        if (isAdmin(roles)) {
            return "管理";
        }
        return resolveDisplayName(realName, nickname, uid, roles);
    }

    public static String resolveUidAlias(String uid, String email) {
        if (email != null) {
            String trimmed = email.trim();
            int atIndex = trimmed.indexOf('@');
            if (atIndex > 0) {
                String alias = trimmed.substring(0, atIndex).replaceAll("[^A-Za-z0-9_]", "");
                if (!alias.isBlank()) {
                    return alias.length() > 10 ? alias.substring(0, 10) : alias;
                }
            }
        }
        return uid != null ? uid.trim() : "";
    }
}
