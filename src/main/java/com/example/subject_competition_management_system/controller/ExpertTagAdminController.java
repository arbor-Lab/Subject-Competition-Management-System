package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.experttag.ExpertTagRequest;
import com.example.subject_competition_management_system.dto.experttag.ExpertTagResponse;
import com.example.subject_competition_management_system.service.ExpertTagService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/expert-tags")
@PreAuthorize("hasRole('ADMIN')")
public class ExpertTagAdminController {

    @Autowired
    private ExpertTagService expertTagService;

    @GetMapping
    public ResponseEntity<List<ExpertTagResponse>> getAllTags() {
        return ResponseEntity.ok(expertTagService.getAllTagResponses());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ExpertTagResponse> getTagById(@PathVariable Long id) {
        return ResponseEntity.ok(expertTagService.getTagResponseById(id));
    }

    @PostMapping
    public ResponseEntity<ExpertTagResponse> createTag(@RequestBody ExpertTagRequest tag) {
        return ResponseEntity.ok(expertTagService.createTag(tag));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ExpertTagResponse> updateTag(@PathVariable Long id, @RequestBody ExpertTagRequest tag) {
        return ResponseEntity.ok(expertTagService.updateTag(id, tag));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTag(@PathVariable Long id) {
        expertTagService.deleteTag(id);
        return ResponseEntity.ok().build();
    }
}
