package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.review.ReviewTemplateDto;
import com.example.subject_competition_management_system.service.ReviewTemplateService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/review-templates")
public class ReviewTemplateController {

    @Autowired
    private ReviewTemplateService reviewTemplateService;

    @GetMapping("/competition/{competitionId}")
    public ResponseEntity<ReviewTemplateDto> getTemplate(@PathVariable Long competitionId) {
        return ResponseEntity.ok(reviewTemplateService.getTemplateByCompetition(competitionId));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasRole('TEACHER') or hasRole('EXPERT')")
    public ResponseEntity<ReviewTemplateDto> saveTemplate(@RequestBody ReviewTemplateDto dto) {
        return ResponseEntity.ok(reviewTemplateService.createOrUpdateTemplate(dto));
    }
}
