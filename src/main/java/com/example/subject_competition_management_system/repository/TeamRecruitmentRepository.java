package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.TeamRecruitment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TeamRecruitmentRepository extends JpaRepository<TeamRecruitment, Long> {
    List<TeamRecruitment> findByStatusOrderByCreateTimeDesc(Integer status);
    Page<TeamRecruitment> findByStatusOrderByCreateTimeDesc(Integer status, Pageable pageable);
    
    // Find by competition (via team)
    @Query("SELECT tr FROM TeamRecruitment tr JOIN tr.team t WHERE t.competition.id = :competitionId AND tr.status = 1 ORDER BY tr.createTime DESC")
    List<TeamRecruitment> findByCompetitionId(Long competitionId);

    List<TeamRecruitment> findByTeamId(Long teamId);
    List<TeamRecruitment> findByTeamIdAndStatus(Long teamId, Integer status);
}
