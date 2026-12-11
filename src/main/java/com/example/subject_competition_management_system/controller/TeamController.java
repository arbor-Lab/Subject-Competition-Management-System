package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.team.TeamCreateRequest;
import com.example.subject_competition_management_system.dto.team.TeamUpdateRequest;
import com.example.subject_competition_management_system.dto.team.TeamApplicationResponse;
import com.example.subject_competition_management_system.dto.team.TeamResponse;
import com.example.subject_competition_management_system.dto.response.MessageResponse;
import com.example.subject_competition_management_system.security.services.UserDetailsImpl;
import com.example.subject_competition_management_system.service.TeamService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/teams")
public class TeamController {

    @Autowired
    private TeamService teamService;

    @PostMapping
    public ResponseEntity<TeamResponse> createTeam(@Valid @RequestBody TeamCreateRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(teamService.createTeam(request, userDetails.getUid()));
    }

    @GetMapping("/competition/{competitionId}")
    public ResponseEntity<List<TeamResponse>> getTeamsByCompetition(
            @PathVariable Long competitionId,
            @RequestParam(required = false, defaultValue = "false") boolean includeEnded) {
        return ResponseEntity.ok(teamService.getTeamsByCompetition(competitionId, includeEnded));
    }

    @GetMapping("/my")
    public ResponseEntity<List<TeamResponse>> getMyTeams(@RequestParam(required = false, defaultValue = "false") boolean includeEnded) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(teamService.getMyTeams(userDetails.getUid(), includeEnded));
    }

    @PostMapping("/{teamId}/join")
    public ResponseEntity<?> joinTeam(@PathVariable Long teamId) {
        // Direct join (deprecated in favor of apply)
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        teamService.joinTeam(teamId, userDetails.getUid());
        return ResponseEntity.ok("加入队伍成功");
    }

    @PostMapping("/{teamId}/apply")
    public ResponseEntity<?> applyToTeam(@PathVariable Long teamId, @RequestBody Map<String, String> body) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        teamService.applyToTeam(teamId, userDetails.getUid(), body.get("message"));
        return ResponseEntity.ok("申请已提交");
    }

    @PostMapping("/applications/{applicationId}/handle")
    public ResponseEntity<?> handleApplication(@PathVariable Long applicationId, @RequestBody Map<String, Boolean> body) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        teamService.handleApplication(applicationId, userDetails.getUid(), body.get("accept"));
        return ResponseEntity.ok("申请已处理");
    }

    @DeleteMapping("/{teamId}/members/{userId}")
    public ResponseEntity<?> kickMember(@PathVariable Long teamId, @PathVariable String userId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        teamService.kickMember(teamId, userId, userDetails.getUid());
        return ResponseEntity.ok("成员已移除");
    }

    @PostMapping("/{teamId}/leave")
    public ResponseEntity<?> leaveTeam(@PathVariable Long teamId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        teamService.leaveTeam(teamId, userDetails.getUid());
        return ResponseEntity.ok("已退出队伍");
    }

    @PostMapping("/{teamId}/invite")
    public ResponseEntity<?> inviteUser(@PathVariable Long teamId, @RequestBody Map<String, String> body) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        String uid = body.get("uid");
        if (uid == null) {
            return ResponseEntity.badRequest().body("用户ID不能为空");
        }
        teamService.inviteUser(teamId, uid, userDetails.getUid());
        return ResponseEntity.ok("邀请已发送");
    }

    @PostMapping("/{teamId}/dissolve")
    public ResponseEntity<?> dissolveTeam(@PathVariable Long teamId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        teamService.dissolveTeam(teamId, userDetails.getUid());
        return ResponseEntity.ok("队伍已解散");
    }
    
    @PostMapping("/applications/{applicationId}/respond")
    public ResponseEntity<?> respondToInvitation(@PathVariable Long applicationId, @RequestBody Map<String, Boolean> body) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        teamService.respondToInvitation(applicationId, userDetails.getUid(), body.get("accept"));
        return ResponseEntity.ok("响应已记录");
    }

    @PostMapping("/{teamId}/transfer/{newCaptainId}")
    public ResponseEntity<?> transferCaptain(@PathVariable Long teamId, @PathVariable String newCaptainId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        teamService.transferCaptain(teamId, newCaptainId, userDetails.getUid());
        return ResponseEntity.ok("队长已移交");
    }

    @PutMapping("/{teamId}")
    public ResponseEntity<TeamResponse> updateTeam(@PathVariable Long teamId, @Valid @RequestBody TeamUpdateRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(teamService.updateTeam(teamId, request, userDetails.getUid()));
    }
    
    @PostMapping("/{teamId}/register")
    public ResponseEntity<?> submitRegistration(@PathVariable Long teamId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        teamService.submitRegistration(teamId, userDetails.getUid());
        return ResponseEntity.ok(new MessageResponse("报名成功"));
    }

    @GetMapping("/all")
    public ResponseEntity<List<TeamResponse>> getAllTeams(@RequestParam(required = false, defaultValue = "false") boolean includeEnded) {
        return ResponseEntity.ok(teamService.getAllTeams(includeEnded));
    }

    @GetMapping("/{teamId}/applications")
    public ResponseEntity<List<TeamApplicationResponse>> getApplications(@PathVariable Long teamId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(teamService.getApplications(teamId, userDetails.getUid()));
    }

    @GetMapping("/users/search")
    public ResponseEntity<List<com.example.subject_competition_management_system.dto.user.UserPublicProfileResponse>> searchUsers(
            @RequestParam String query, 
            @RequestParam(required = false) String role) {
        return ResponseEntity.ok(teamService.searchUsers(query, role));
    }

    @GetMapping("/users/friends")
    public ResponseEntity<List<com.example.subject_competition_management_system.dto.user.UserPublicProfileResponse>> getFriendsToInvite(@RequestParam(required = false) String role) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(teamService.getFriendsToInvite(userDetails.getUid(), role));
    }
}
