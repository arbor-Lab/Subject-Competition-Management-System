package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.appeal.AppealRequest;
import com.example.subject_competition_management_system.dto.appeal.AppealResponse;
import com.example.subject_competition_management_system.security.SecurityUtils;
import com.example.subject_competition_management_system.service.AppealService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/appeals")
public class AppealController {

    @Autowired
    private AppealService appealService;

    @PostMapping
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<AppealResponse> createAppeal(@RequestBody AppealRequest request) {
        String studentId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(appealService.createAppeal(request, studentId));
    }

    @PostMapping("/remind/{workId}")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Void> remindCaptain(@PathVariable Long workId) {
        String studentId = SecurityUtils.getCurrentUserId();
        appealService.remindCaptainToAppeal(workId, studentId);
        return ResponseEntity.ok().build();
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN') or hasRole('DEPT_ADMIN')")
    public ResponseEntity<List<AppealResponse>> getAllAppeals() {
        return ResponseEntity.ok(appealService.getAllAppeals());
    }

    @GetMapping("/assigned")
    @PreAuthorize("hasRole('TEACHER') or hasRole('EXPERT')")
    public ResponseEntity<List<AppealResponse>> getAssignedAppeals() {
        String arbitratorId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(appealService.getAssignedAppeals(arbitratorId));
    }

    @PostMapping("/{id}/handle")
    @PreAuthorize("hasRole('ADMIN') or hasRole('DEPT_ADMIN')")
    public ResponseEntity<AppealResponse> handleAppeal(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        String status = body.get("status");
        String feedback = body.get("feedback");
        return ResponseEntity.ok(appealService.handleAppeal(id, status, feedback));
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasRole('ADMIN') or hasRole('DEPT_ADMIN')")
    public ResponseEntity<AppealResponse> assignArbitrator(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        String arbitratorId = body.get("arbitratorId");
        return ResponseEntity.ok(appealService.assignArbitrator(id, arbitratorId));
    }

    @PostMapping("/{id}/arbitrate")
    @PreAuthorize("hasRole('TEACHER') or hasRole('EXPERT')")
    public ResponseEntity<AppealResponse> submitArbitration(
            @PathVariable Long id,
            @RequestBody AppealRequest request) {
        String arbitratorId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(appealService.submitArbitrationReview(id, request, arbitratorId));
    }
}
