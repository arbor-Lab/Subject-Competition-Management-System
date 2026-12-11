package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.admin.UserCreateRequest;
import com.example.subject_competition_management_system.dto.admin.UserResponse;
import com.example.subject_competition_management_system.dto.admin.UserUpdateRequest;
import com.example.subject_competition_management_system.service.AdminUserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN') or hasRole('DEPT_ADMIN')")
public class AdminUserController {

    @Autowired
    private AdminUserService adminUserService;

    @PostMapping("/import")
    public ResponseEntity<String> importUsers(@RequestParam("file") MultipartFile file, HttpServletRequest httpRequest) {
        String operator = SecurityContextHolder.getContext().getAuthentication().getName();
        String ip = httpRequest.getRemoteAddr();
        return ResponseEntity.ok(adminUserService.importUsers(file, ip, operator));
    }

    @GetMapping
    public ResponseEntity<Page<UserResponse>> getUsers(
            @RequestParam(required = false) String uid,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        try {
            System.out.println(">>> Fetching users: uid=" + uid + ", role=" + role + ", status=" + status);
            Pageable pageable = PageRequest.of(page, size);
            Page<UserResponse> result = adminUserService.getUsers(uid, role, status, pageable);
            System.out.println(">>> Fetching users success, count=" + result.getTotalElements());
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            System.err.println(">>> Fetching users failed: " + e.getMessage());
            e.printStackTrace();
            throw e;
        }
    }

    @PostMapping
    public ResponseEntity<UserResponse> createUser(@Valid @RequestBody UserCreateRequest request, HttpServletRequest httpRequest) {
        String operator = SecurityContextHolder.getContext().getAuthentication().getName();
        String ip = httpRequest.getRemoteAddr();
        return ResponseEntity.ok(adminUserService.createUser(request, ip, operator));
    }

    @PutMapping("/{uid}")
    public ResponseEntity<UserResponse> updateUser(
            @PathVariable String uid,
            @Valid @RequestBody UserUpdateRequest request,
            HttpServletRequest httpRequest
    ) {
        String operator = SecurityContextHolder.getContext().getAuthentication().getName();
        String ip = httpRequest.getRemoteAddr();
        return ResponseEntity.ok(adminUserService.updateUser(uid, request, ip, operator));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<?> deleteUser(@PathVariable String uid, HttpServletRequest httpRequest) {
        String operator = SecurityContextHolder.getContext().getAuthentication().getName();
        String ip = httpRequest.getRemoteAddr();
        adminUserService.deleteUser(uid, ip, operator);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{uid}/hard")
    public ResponseEntity<?> hardDeleteUser(@PathVariable String uid, HttpServletRequest httpRequest) {
        String operator = SecurityContextHolder.getContext().getAuthentication().getName();
        String ip = httpRequest.getRemoteAddr();
        adminUserService.hardDeleteUser(uid, ip, operator);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{uid}/reset-password")
    public ResponseEntity<?> resetPassword(
            @PathVariable String uid,
            @RequestBody Map<String, String> payload,
            HttpServletRequest httpRequest
    ) {
        String newPassword = payload.get("password");
        if (newPassword == null || newPassword.length() < 6) {
            return ResponseEntity.badRequest().body("Password must be at least 6 characters");
        }
        String operator = SecurityContextHolder.getContext().getAuthentication().getName();
        String ip = httpRequest.getRemoteAddr();
        adminUserService.resetPassword(uid, newPassword, ip, operator);
        return ResponseEntity.ok().build();
    }
}
