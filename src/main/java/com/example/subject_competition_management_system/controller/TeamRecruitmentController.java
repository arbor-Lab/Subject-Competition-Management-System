package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.team.RecruitmentRequest;
import com.example.subject_competition_management_system.dto.team.RecruitmentResponse;
import com.example.subject_competition_management_system.security.services.UserDetailsImpl;
import com.example.subject_competition_management_system.service.TeamRecruitmentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/recruitments")
public class TeamRecruitmentController {

    @Autowired
    private TeamRecruitmentService recruitmentService;

    @GetMapping
    public ResponseEntity<List<RecruitmentResponse>> getAllRecruitments(
            @RequestParam(required = false) Long competitionId,
            @RequestParam(required = false) String tag) {
        if (competitionId != null) {
            return ResponseEntity.ok(recruitmentService.getRecruitmentsByCompetition(competitionId));
        }
        if (tag != null && !tag.isEmpty()) {
            return ResponseEntity.ok(recruitmentService.getRecruitmentsByTag(tag));
        }
        return ResponseEntity.ok(recruitmentService.getAllActiveRecruitments());
    }

    @PostMapping
    public ResponseEntity<RecruitmentResponse> createRecruitment(@RequestBody RecruitmentRequest request,
                                                                 @AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(recruitmentService.createRecruitment(request, userDetails.getUid()));
    }

    @GetMapping("/my")
    public ResponseEntity<List<RecruitmentResponse>> getMyRecruitments(@AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(recruitmentService.getMyTeamRecruitments(userDetails.getUid()));
    }

    @PostMapping("/{teamId}/stop")
    public ResponseEntity<?> stopRecruitment(@PathVariable Long teamId,
                                             @AuthenticationPrincipal UserDetailsImpl userDetails) {
        recruitmentService.stopRecruitment(teamId, userDetails.getUid());
        return ResponseEntity.ok("该队伍的所有招募已停止");
    }

    @PostMapping("/stop/{recruitmentId}")
    public ResponseEntity<?> stopRecruitmentById(@PathVariable Long recruitmentId,
                                                 @AuthenticationPrincipal UserDetailsImpl userDetails) {
        recruitmentService.stopRecruitmentById(recruitmentId, userDetails.getUid());
        return ResponseEntity.ok("招募已停止");
    }
}
