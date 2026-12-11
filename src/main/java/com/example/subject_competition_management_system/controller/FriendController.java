package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.user.FriendRequestResponse;
import com.example.subject_competition_management_system.dto.user.UserPublicProfileResponse;
import com.example.subject_competition_management_system.security.services.UserDetailsImpl;
import com.example.subject_competition_management_system.service.FriendService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/friends")
public class FriendController {

    @Autowired
    private FriendService friendService;

    @PostMapping("/request/{userId}")
    public ResponseEntity<?> sendRequest(@PathVariable String userId, @RequestParam(required = false) String message) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        friendService.sendFriendRequest(userDetails.getUid(), userId, message);
        return ResponseEntity.ok("好友请求已发送");
    }

    @PostMapping("/respond/{requestId}")
    public ResponseEntity<?> respondToRequest(@PathVariable Long requestId, @RequestParam boolean accept) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        friendService.respondToRequest(requestId, userDetails.getUid(), accept);
        return ResponseEntity.ok(accept ? "请求已接受" : "请求已拒绝");
    }

    @GetMapping("/status/{userId}")
    public ResponseEntity<String> getFriendshipStatus(@PathVariable String userId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(friendService.getFriendshipStatus(userDetails.getUid(), userId));
    }

    @GetMapping("/list")
    public ResponseEntity<List<UserPublicProfileResponse>> getFriends() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(friendService.getFriends(userDetails.getUid()));
    }

    @GetMapping("/requests")
    public ResponseEntity<List<FriendRequestResponse>> getPendingRequests() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(friendService.getFriendRequests(userDetails.getUid()));
    }

    @GetMapping("/recommendations")
    public ResponseEntity<List<UserPublicProfileResponse>> getRecommendedFriends() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(friendService.getRecommendedFriends(userDetails.getUid()));
    }
}
