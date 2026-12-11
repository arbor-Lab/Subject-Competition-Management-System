package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.config.ExpertTagCatalog;
import com.example.subject_competition_management_system.dto.experttag.ExpertTagRequest;
import com.example.subject_competition_management_system.dto.experttag.ExpertTagResponse;
import com.example.subject_competition_management_system.entity.ExpertTag;
import com.example.subject_competition_management_system.repository.ExpertTagRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ExpertTagService {

    @Autowired
    private ExpertTagRepository expertTagRepository;

    @Cacheable(value = "expertTags")
    @Transactional(readOnly = true)
    public List<ExpertTagResponse> getAllTagResponses() {
        return expertTagRepository.findAllByGroupNameOrderByNameAsc(ExpertTagCatalog.DOMAIN_GROUP).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ExpertTag getTagById(Long id) {
        return expertTagRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new RuntimeException("Expert tag not found with id: " + id));
    }

    @Transactional(readOnly = true)
    public ExpertTagResponse getTagResponseById(Long id) {
        return toResponse(getTagById(id));
    }

    @Transactional
    @CacheEvict(value = "expertTags", allEntries = true)
    public ExpertTagResponse createTag(ExpertTagRequest request) {
        String normalizedName = normalizeRequiredName(request.getName());
        if (expertTagRepository.findByNameIgnoreCase(normalizedName).isPresent()) {
            throw new RuntimeException("Expert tag name already exists: " + normalizedName);
        }

        ExpertTag tag = new ExpertTag();
        tag.setName(normalizedName);
        tag.setGroupName(ExpertTagCatalog.DOMAIN_GROUP);
        tag.setDescription(normalizeOptional(request.getDescription()));
        tag = expertTagRepository.save(tag);
        tag.setRelatedTags(resolveRelatedTags(request.getRelatedTags(), normalizedName));

        return toResponse(expertTagRepository.save(tag));
    }

    @Transactional
    @CacheEvict(value = "expertTags", allEntries = true)
    public ExpertTagResponse updateTag(Long id, ExpertTagRequest tagDetails) {
        ExpertTag tag = getTagById(id);
        String normalizedName = normalizeRequiredName(tagDetails.getName());

        // Check if name is being changed and if new name already exists
        ExpertTag existingTag = expertTagRepository.findByNameIgnoreCase(normalizedName).orElse(null);
        if (existingTag != null && !Objects.equals(existingTag.getId(), tag.getId())) {
            throw new RuntimeException("Expert tag name already exists: " + normalizedName);
        }

        tag.setName(normalizedName);
        tag.setGroupName(ExpertTagCatalog.DOMAIN_GROUP);
        tag.setDescription(normalizeOptional(tagDetails.getDescription()));
        tag.setRelatedTags(resolveRelatedTags(tagDetails.getRelatedTags(), normalizedName));

        return toResponse(expertTagRepository.save(tag));
    }

    @Transactional
    @CacheEvict(value = "expertTags", allEntries = true)
    public void deleteTag(Long id) {
        ExpertTag tag = getTagById(id);
        expertTagRepository.delete(Objects.requireNonNull(tag));
    }

    private ExpertTagResponse toResponse(ExpertTag tag) {
        ExpertTagResponse response = new ExpertTagResponse();
        response.setId(tag.getId());
        response.setName(tag.getName());
        response.setGroupName(tag.getGroupName());
        response.setDescription(tag.getDescription());
        response.setRelatedTags(tag.getRelatedTags().stream()
                .map(ExpertTag::getName)
                .filter(Objects::nonNull)
                .collect(Collectors.toList()));
        return response;
    }

    private List<ExpertTag> resolveRelatedTags(List<String> relatedTagNames, String currentTagName) {
        if (relatedTagNames == null || relatedTagNames.isEmpty()) {
            return new ArrayList<>();
        }

        List<ExpertTag> resolved = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String relatedTagName : relatedTagNames) {
            String normalized = normalizeOptional(relatedTagName);
            if (normalized == null || normalized.equalsIgnoreCase(currentTagName)) {
                continue;
            }

            String dedupeKey = normalized.toLowerCase(Locale.ROOT);
            if (!seen.add(dedupeKey)) {
                continue;
            }

            ExpertTag existing = expertTagRepository.findByNameIgnoreCase(normalized).orElse(null);
            if (existing != null) {
                if (ExpertTagCatalog.DOMAIN_GROUP.equals(existing.getGroupName())) {
                    continue;
                }
                if (!ExpertTagCatalog.SKILL_GROUP.equals(existing.getGroupName())) {
                    existing.setGroupName(ExpertTagCatalog.SKILL_GROUP);
                    existing = expertTagRepository.save(existing);
                }
                resolved.add(existing);
                continue;
            }

            ExpertTag created = new ExpertTag();
            created.setName(normalized);
            created.setGroupName(ExpertTagCatalog.SKILL_GROUP);
            resolved.add(expertTagRepository.save(created));
        }

        return resolved;
    }

    private String normalizeRequiredName(String value) {
        String normalized = normalizeOptional(value);
        if (normalized == null) {
            throw new RuntimeException("Expert tag name is required");
        }
        return normalized;
    }

    private String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
