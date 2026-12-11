package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.ReviewTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ReviewTemplateRepository extends JpaRepository<ReviewTemplate, Long> {
    Optional<ReviewTemplate> findByCompetitionId(Long competitionId);
}
