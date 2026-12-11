package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.competition.CompetitionRequest;
import com.example.subject_competition_management_system.dto.competition.CompetitionResponse;
import com.example.subject_competition_management_system.dto.response.MessageResponse;
import com.example.subject_competition_management_system.security.services.UserDetailsImpl;
import com.example.subject_competition_management_system.service.CompetitionService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/competitions")
public class CompetitionController {
    @Autowired
    private CompetitionService competitionService;

    @GetMapping("/active")
    public ResponseEntity<List<CompetitionResponse>> getActiveCompetitions() {
        return ResponseEntity.ok(competitionService.getActiveCompetitions());
    }

    @GetMapping
    public ResponseEntity<Page<CompetitionResponse>> getAllCompetitions(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createTime").descending());
        return ResponseEntity.ok(competitionService.getAllCompetitions(keyword, status, pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<CompetitionResponse> getCompetitionById(@PathVariable Long id) {
        return ResponseEntity.ok(competitionService.getCompetitionById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasRole('TEACHER') or hasRole('DEPT_ADMIN')")
    public ResponseEntity<CompetitionResponse> createCompetition(@Valid @RequestBody CompetitionRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        CompetitionResponse competition = competitionService.createCompetition(request, userDetails.getUid());
        return ResponseEntity.ok(competition);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or hasRole('TEACHER') or hasRole('DEPT_ADMIN')")
    public ResponseEntity<?> updateCompetition(@PathVariable Long id, @Valid @RequestBody CompetitionRequest request) {
        competitionService.updateCompetition(id, request);
        return ResponseEntity.ok(new MessageResponse("竞赛更新成功"));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or hasRole('DEPT_ADMIN')")
    public ResponseEntity<?> deleteCompetition(@PathVariable Long id) {
        competitionService.deleteCompetition(id);
        return ResponseEntity.ok(new MessageResponse("竞赛删除成功"));
    }

    @PostMapping("/{id}/reserve")
    public ResponseEntity<?> reserveCompetition(@PathVariable Long id) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        competitionService.reserveCompetition(id, userDetails.getUid());
        return ResponseEntity.ok("操作成功");
    }

    @DeleteMapping("/{id}/reserve")
    public ResponseEntity<?> cancelReservation(@PathVariable Long id) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        competitionService.cancelReservation(id, userDetails.getUid());
        return ResponseEntity.ok("操作成功");
    }

    @GetMapping("/my-reservations")
    public ResponseEntity<List<Long>> getMyReservations() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(competitionService.getMyReservedCompetitionIds(userDetails.getUid()));
    }

    @GetMapping("/my-reserved")
    public ResponseEntity<List<CompetitionResponse>> getMyReservedCompetitions() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(competitionService.getMyReservedCompetitions(userDetails.getUid()));
    }

    // --- Status Transitions ---

    @PostMapping("/{id}/announce")
    @PreAuthorize("hasRole('ADMIN') or hasRole('DEPT_ADMIN')")
    public ResponseEntity<?> announceResults(@PathVariable Long id) {
        competitionService.announceResults(id);
        return ResponseEntity.ok(new MessageResponse("结果已公示"));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('ADMIN') or hasRole('DEPT_ADMIN') or hasRole('TEACHER')")
    public ResponseEntity<?> cancelCompetition(@PathVariable Long id) {
        competitionService.cancelCompetition(id);
        return ResponseEntity.ok(new MessageResponse("竞赛已取消"));
    }

    @PostMapping("/{id}/auto-score")
    @PreAuthorize("hasRole('ADMIN') or hasRole('DEPT_ADMIN')")
    public ResponseEntity<?> autoScoreCompetition(@PathVariable Long id) {
        competitionService.autoScoreCompetition(id);
        return ResponseEntity.ok(new MessageResponse("自动评分任务已完成"));
    }

    @PostMapping("/{id}/start-review")
    @PreAuthorize("hasRole('ADMIN') or hasRole('DEPT_ADMIN')")
    public ResponseEntity<?> startReview(@PathVariable Long id) {
        competitionService.startReview(id);
        return ResponseEntity.ok(new MessageResponse("评审已开始"));
    }

    @GetMapping("/recommend/me")
    public ResponseEntity<List<CompetitionResponse>> getRecommendedCompetitions() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        return ResponseEntity.ok(competitionService.recommendCompetitions(userDetails.getUid()));
    }

}
