package com.example.subject_competition_management_system.security;

import com.example.subject_competition_management_system.security.services.UserDetailsImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class SecurityUtils {

    public static UserDetailsImpl getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || authentication.getPrincipal().equals("anonymousUser")) {
            return null;
        }
        return (UserDetailsImpl) authentication.getPrincipal();
    }

    public static String getCurrentUserId() {
        UserDetailsImpl user = getCurrentUser();
        return user != null ? user.getUid() : null;
    }

    public static Long getCurrentUserDepartmentId() {
        UserDetailsImpl user = getCurrentUser();
        return user != null ? user.getDepartmentId() : null;
    }

    public static boolean hasRole(String role) {
        UserDetailsImpl user = getCurrentUser();
        if (user == null) return false;
        return user.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals(role));
    }

    public static boolean isSuperAdmin() {
        return hasRole("ROLE_ADMIN");
    }

    public static boolean isDeptAdmin() {
        return hasRole("ROLE_DEPT_ADMIN");
    }
}
