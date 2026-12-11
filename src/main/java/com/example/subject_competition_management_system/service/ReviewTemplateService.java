package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.dto.review.ReviewTemplateDto;
import com.example.subject_competition_management_system.entity.Competition;
import com.example.subject_competition_management_system.entity.ReviewTemplate;
import com.example.subject_competition_management_system.repository.CompetitionRepository;
import com.example.subject_competition_management_system.repository.ReviewTemplateRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
public class ReviewTemplateService {

    @Autowired
    private ReviewTemplateRepository reviewTemplateRepository;

    @Autowired
    private CompetitionRepository competitionRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Transactional
    public ReviewTemplateDto createOrUpdateTemplate(ReviewTemplateDto dto) {
        Competition competition = competitionRepository.findById(Objects.requireNonNull(dto.getCompetitionId()))
                .orElseThrow(() -> new RuntimeException("竞赛不存在"));

        ReviewTemplate template = reviewTemplateRepository.findByCompetitionId(dto.getCompetitionId())
                .orElse(new ReviewTemplate());

        template.setCompetition(competition);
        template.setTitle(dto.getTitle());

        // Update criteria
        template.getCriteria().clear();
        if (dto.getCriteria() != null) {
            for (ReviewTemplateDto.Criterion cDto : dto.getCriteria()) {
                com.example.subject_competition_management_system.entity.ReviewTemplateCriteria criterion = new com.example.subject_competition_management_system.entity.ReviewTemplateCriteria();
                criterion.setTemplate(template);
                criterion.setName(cDto.getLabel() != null ? cDto.getLabel() : cDto.getKey());
                criterion.setWeight(cDto.getWeight() != null ? cDto.getWeight() : 0.0);
                template.getCriteria().add(criterion);
            }
        }

        template = reviewTemplateRepository.save(template);
        return mapToDto(template);
    }

    public ReviewTemplateDto getTemplateByCompetition(Long competitionId) {
        return reviewTemplateRepository.findByCompetitionId(competitionId)
                .map(this::mapToDto)
                .orElse(null);
    }

    private ReviewTemplateDto mapToDto(ReviewTemplate template) {
        ReviewTemplateDto dto = new ReviewTemplateDto();
        dto.setId(template.getId());
        dto.setCompetitionId(template.getCompetition().getId());
        dto.setTitle(template.getTitle());
        
        if (template.getCriteria() != null) {
            dto.setCriteria(template.getCriteria().stream().map(c -> {
                ReviewTemplateDto.Criterion cDto = new ReviewTemplateDto.Criterion();
                cDto.setLabel(c.getName());
                cDto.setKey(c.getName());
                cDto.setWeight(c.getWeight());
                return cDto;
            }).collect(java.util.stream.Collectors.toList()));
        }
        return dto;
    }
}
