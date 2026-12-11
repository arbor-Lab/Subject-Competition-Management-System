package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.tag.DomainCapabilitiesUpdateRequest;
import com.example.subject_competition_management_system.dto.tag.DomainWithCapabilitiesDto;
import com.example.subject_competition_management_system.dto.tag.TagLiteDto;
import com.example.subject_competition_management_system.dto.tag.TagRequest;
import com.example.subject_competition_management_system.service.UnifiedTagService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/tags")
@PreAuthorize("hasRole('ADMIN')")
public class TagAdminController {

    @Autowired
    private UnifiedTagService unifiedTagService;

    @GetMapping("/domains")
    public ResponseEntity<List<TagLiteDto>> getDomains() {
        return ResponseEntity.ok(unifiedTagService.getDomains());
    }

    @GetMapping("/capabilities")
    public ResponseEntity<List<TagLiteDto>> getCapabilities() {
        return ResponseEntity.ok(unifiedTagService.getCapabilities());
    }

    @PostMapping("/domains")
    public ResponseEntity<TagLiteDto> createDomain(@RequestBody TagRequest request) {
        return ResponseEntity.ok(unifiedTagService.createDomain(request));
    }

    @PostMapping("/capabilities")
    public ResponseEntity<TagLiteDto> createCapability(@RequestBody TagRequest request) {
        return ResponseEntity.ok(unifiedTagService.createCapability(request));
    }

    @PutMapping("/domains/{id}")
    public ResponseEntity<TagLiteDto> updateDomain(@PathVariable Long id, @RequestBody TagRequest request) {
        return ResponseEntity.ok(unifiedTagService.updateDomain(id, request));
    }

    @PutMapping("/capabilities/{id}")
    public ResponseEntity<TagLiteDto> updateCapability(@PathVariable Long id, @RequestBody TagRequest request) {
        return ResponseEntity.ok(unifiedTagService.updateCapability(id, request));
    }

    @PutMapping("/domains/{id}/capabilities")
    public ResponseEntity<DomainWithCapabilitiesDto> updateDomainCapabilities(
            @PathVariable Long id,
            @RequestBody DomainCapabilitiesUpdateRequest request
    ) {
        return ResponseEntity.ok(unifiedTagService.updateDomainCapabilities(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTag(@PathVariable Long id) {
        unifiedTagService.deactivateTag(id);
        return ResponseEntity.ok().build();
    }
}
