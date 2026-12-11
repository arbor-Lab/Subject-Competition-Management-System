package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.CompetitionAward;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface CompetitionAwardRepository extends JpaRepository<CompetitionAward, Long> {
    List<CompetitionAward> findByCompetitionId(Long competitionId);

    List<CompetitionAward> findByCompetitionIdIn(java.util.Collection<Long> competitionIds);
}
