package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.review.ReviewResponse;
import com.example.subject_competition_management_system.dto.review.ReviewSubmitRequest;
import com.example.subject_competition_management_system.security.services.UserDetailsImpl;
import com.example.subject_competition_management_system.service.ReviewService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    @Autowired
    private ReviewService reviewService;

    @PostMapping
    @PreAuthorize("hasRole('TEACHER') or hasRole('ADMIN') or hasRole('EXPERT')")
    public ResponseEntity<?> submitReview(@RequestBody ReviewSubmitRequest request,
                                          @AuthenticationPrincipal UserDetailsImpl userDetails) {
        reviewService.submitReview(request, userDetails.getUid());
        return ResponseEntity.ok("评审提交成功");
    }

    @GetMapping("/work/{workId}/public")
    public ResponseEntity<List<ReviewResponse>> getPublicReviewsByWork(@PathVariable Long workId) {
        return ResponseEntity.ok(reviewService.getPublicReviewsByWork(workId));
    }

    @PostMapping("/robot/one-click/{competitionId}")
    @PreAuthorize("hasRole('EXPERT')")
    public ResponseEntity<?> robotOneClickReview(@PathVariable Long competitionId,
                                                @AuthenticationPrincipal UserDetailsImpl userDetails) {
        reviewService.robotOneClickReview(competitionId, userDetails.getUid());
        return ResponseEntity.ok("机器人一键评审完成");
    }
}
