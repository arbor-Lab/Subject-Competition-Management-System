package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.competition.CompetitionResponse;
import com.example.subject_competition_management_system.dto.recommendation.TeammateRecommendationResponse;
import com.example.subject_competition_management_system.entity.UserProfile;
import com.example.subject_competition_management_system.security.services.UserDetailsImpl;
import com.example.subject_competition_management_system.service.RecommendationService;
import com.example.subject_competition_management_system.repository.TeamRecruitmentRepository;
import com.example.subject_competition_management_system.entity.TeamRecruitment;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    @Autowired
    private RecommendationService recommendationService;

    @Autowired
    private TeamRecruitmentRepository recruitmentRepository;

    @GetMapping("/teammates/{recruitmentId}")
    public ResponseEntity<List<TeammateRecommendationResponse>> getRecommendedTeammates(@PathVariable Long recruitmentId) {
        return ResponseEntity.ok(recommendationService.getRecommendedTeammates(recruitmentId));
    }

    @GetMapping("/advisors")
    public ResponseEntity<List<UserProfile>> getRecommendedAdvisors(
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            @RequestParam(required = false) Long teamId) {
        String uid = userDetails.getUid();
        if (teamId != null) {
            List<TeamRecruitment> recruitments = recruitmentRepository.findByTeamIdAndStatus(teamId, 1);
            if (!recruitments.isEmpty()) {
                return ResponseEntity.ok(recommendationService.getRecommendedAdvisors(recruitments.get(0).getId()));
            }
        }
        return ResponseEntity.ok(recommendationService.getRecommendedAdvisors(uid));
    }

    @GetMapping("/advisors/{recruitmentId}")
    public ResponseEntity<List<UserProfile>> getRecommendedAdvisorsByRecruitment(@PathVariable Long recruitmentId) {
        return ResponseEntity.ok(recommendationService.getRecommendedAdvisors(recruitmentId));
    }

    @GetMapping("/competitions")
    public ResponseEntity<List<CompetitionResponse>> getRecommendedCompetitions(@AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(recommendationService.getRecommendedCompetitions(userDetails.getUid()));
    }
}
