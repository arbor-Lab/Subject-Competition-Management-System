package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.CompetitionScoringItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface CompetitionScoringItemRepository extends JpaRepository<CompetitionScoringItem, Long> {
    List<CompetitionScoringItem> findByCompetitionId(Long competitionId);
}
