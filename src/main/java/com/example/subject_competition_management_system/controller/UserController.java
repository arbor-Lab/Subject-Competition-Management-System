package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.user.ChangePasswordRequest;
import com.example.subject_competition_management_system.dto.user.UserPublicProfileResponse;
import com.example.subject_competition_management_system.dto.tag.ProfileTagsUpdateRequest;
import com.example.subject_competition_management_system.dto.tag.ReviewDomainsUpdateRequest;
import com.example.subject_competition_management_system.dto.tag.UserTagProfileDto;
import com.example.subject_competition_management_system.service.FriendService;
import com.example.subject_competition_management_system.service.TeamService;
import com.example.subject_competition_management_system.dto.user.UpdateProfileRequest;
import com.example.subject_competition_management_system.dto.user.UserProfileResponse;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.security.services.UserDetailsImpl;
import com.example.subject_competition_management_system.service.UnifiedTagService;
import com.example.subject_competition_management_system.service.UserService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/users")
public class UserController {

    @Autowired
    private UserService userService;

    @Autowired
    private FriendService friendService;

    @Autowired
    private TeamService teamService;

    @Autowired
    private UnifiedTagService unifiedTagService;

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<UserProfileResponse> getCurrentUser(@AuthenticationPrincipal com.example.subject_competition_management_system.security.services.UserDetailsImpl userDetails) {
        return ResponseEntity.ok(userService.getUserProfileResponse(userDetails.getUid()));
    }

    @PutMapping("/me")
    public ResponseEntity<UserProfileResponse> updateProfile(@RequestBody UpdateProfileRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();

        userService.updateProfile(userDetails.getUid(), request);
        return ResponseEntity.ok(userService.getUserProfileResponse(userDetails.getUid()));
    }

    @PutMapping("/me/profile-tags")
    public ResponseEntity<UserTagProfileDto> updateProfileTags(@RequestBody ProfileTagsUpdateRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(unifiedTagService.updateProfileTags(userDetails.getUid(), request));
    }

    @PutMapping("/{id}/review-domains")
    @PreAuthorize("hasRole('ADMIN') or hasRole('DEPT_ADMIN')")
    public ResponseEntity<UserTagProfileDto> updateReviewDomains(
            @PathVariable String id,
            @RequestBody ReviewDomainsUpdateRequest request
    ) {
        return ResponseEntity.ok(unifiedTagService.updateReviewDomains(id, request));
    }

    @GetMapping("/{id}/profile")
    public ResponseEntity<UserProfileResponse> getPublicProfile(@PathVariable String id) {
        return ResponseEntity.ok(userService.getUserProfileResponse(id));
    }

    @GetMapping("/{id}/card")
    public ResponseEntity<UserPublicProfileResponse> getUserCard(@PathVariable String id) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String currentUserId = null;
        if (authentication != null && authentication.getPrincipal() instanceof UserDetailsImpl) {
            currentUserId = ((UserDetailsImpl) authentication.getPrincipal()).getUid();
        }
        User user = userService.getUserById(id);
        return ResponseEntity.ok(friendService.mapToPublicProfile(user, currentUserId));
    }

    @GetMapping("/me/earned-awards")
    public ResponseEntity<List<String>> getMyEarnedAwards() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(teamService.getEarnedAwards(userDetails.getUid()));
    }

    @PostMapping("/me/change-password")
    public ResponseEntity<?> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();

        userService.changePassword(userDetails.getUid(), request);
        return ResponseEntity.ok().build();
    }
}
