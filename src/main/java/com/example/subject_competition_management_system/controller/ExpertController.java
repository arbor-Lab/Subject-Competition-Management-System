package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.competition.CompetitionResponse;
import com.example.subject_competition_management_system.dto.user.UserPublicProfileResponse;
import com.example.subject_competition_management_system.security.services.UserDetailsImpl;
import com.example.subject_competition_management_system.service.ExpertService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/experts")
public class ExpertController {

    @Autowired
    private ExpertService expertService;

    @GetMapping("/match/competition/{competitionId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DEPT_ADMIN')")
    public ResponseEntity<List<UserPublicProfileResponse>> getMatchingExperts(@PathVariable Long competitionId) {
        return ResponseEntity.ok(expertService.findMatchingExperts(competitionId));
    }

    @GetMapping("/match/expert/{userId}")
    @PreAuthorize("hasRole('TEACHER') or hasRole('ADMIN') or hasRole('EXPERT')")
    public ResponseEntity<List<CompetitionResponse>> getMatchingCompetitions(@PathVariable String userId) {
        return ResponseEntity.ok(expertService.findMatchingCompetitions(userId));
    }

    @GetMapping("/match/me")
    @PreAuthorize("hasRole('TEACHER') or hasRole('EXPERT')")
    public ResponseEntity<List<CompetitionResponse>> getMyMatchingCompetitions() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(expertService.findMatchingCompetitions(userDetails.getUid()));
    }
}
