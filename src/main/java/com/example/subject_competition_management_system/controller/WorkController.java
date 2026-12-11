package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.work.WorkGradeRequest;
import com.example.subject_competition_management_system.dto.work.WorkResponse;
import com.example.subject_competition_management_system.dto.work.WorkSubmitRequest;
import com.example.subject_competition_management_system.security.services.UserDetailsImpl;
import com.example.subject_competition_management_system.service.WorkService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/works")
public class WorkController {

    @Autowired
    private WorkService workService;

    @PostMapping
    public ResponseEntity<WorkResponse> submitWork(@Valid @RequestBody WorkSubmitRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(workService.submitWork(request, userDetails.getUid()));
    }

    @GetMapping("/competition/{competitionId}")
    public ResponseEntity<List<WorkResponse>> getWorksByCompetition(@PathVariable Long competitionId) {
        return ResponseEntity.ok(workService.getWorksByCompetition(competitionId));
    }

    @GetMapping("/{workId}")
    public ResponseEntity<WorkResponse> getWorkById(@PathVariable Long workId) {
        return ResponseEntity.ok(workService.getWorkById(workId));
    }

    @PostMapping("/{workId}/grade")
    @PreAuthorize("hasRole('TEACHER') or hasRole('ADMIN') or hasRole('EXPERT')")
    public ResponseEntity<WorkResponse> gradeWork(@PathVariable Long workId, @Valid @RequestBody WorkGradeRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(workService.gradeWork(workId, request, userDetails.getUid()));
    }

    @PostMapping("/{workId}/versions/{versionId}/set-final")
    public ResponseEntity<WorkResponse> setFinalVersion(@PathVariable Long workId, @PathVariable Long versionId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(workService.setFinalVersion(workId, versionId, userDetails.getUid()));
    }

    @PostMapping("/{workId}/versions/{versionId}/rollback")
    public ResponseEntity<WorkResponse> rollbackVersion(@PathVariable Long workId, @PathVariable Long versionId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(workService.rollbackVersion(workId, versionId, userDetails.getUid()));
    }
}
