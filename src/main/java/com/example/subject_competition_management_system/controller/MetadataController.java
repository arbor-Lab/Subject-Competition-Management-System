package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.tag.TagBootstrapResponse;
import com.example.subject_competition_management_system.dto.experttag.ExpertTagResponse;
import com.example.subject_competition_management_system.entity.Department;
import com.example.subject_competition_management_system.repository.DepartmentRepository;
import com.example.subject_competition_management_system.service.ExpertTagService;
import com.example.subject_competition_management_system.service.UnifiedTagService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/metadata")
public class MetadataController {

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private ExpertTagService expertTagService;

    @Autowired
    private UnifiedTagService unifiedTagService;

    @GetMapping("/departments")
    public ResponseEntity<List<Department>> getDepartments() {
        return ResponseEntity.ok(departmentRepository.findAll());
    }

    @GetMapping("/expert-tags")
    public ResponseEntity<List<ExpertTagResponse>> getExpertTags() {
        return ResponseEntity.ok(expertTagService.getAllTagResponses());
    }

    @GetMapping("/tags/bootstrap")
    public ResponseEntity<TagBootstrapResponse> getTagBootstrap() {
        return ResponseEntity.ok(unifiedTagService.getBootstrap());
    }
}
