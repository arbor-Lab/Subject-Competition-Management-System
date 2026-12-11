package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.Work;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WorkRepository extends JpaRepository<Work, Long> {
    List<Work> findByTeamCompetitionId(Long competitionId);
    List<Work> findByTeamCompetitionDepartmentId(Long departmentId);
    Optional<Work> findByTeamId(Long teamId);
}
