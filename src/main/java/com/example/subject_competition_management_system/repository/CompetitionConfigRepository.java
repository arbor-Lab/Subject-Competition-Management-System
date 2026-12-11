package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.CompetitionConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CompetitionConfigRepository extends JpaRepository<CompetitionConfig, Long> {
    List<CompetitionConfig> findByCompetitionId(Long competitionId);
}
