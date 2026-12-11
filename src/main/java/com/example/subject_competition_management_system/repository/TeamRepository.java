package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.Team;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import org.springframework.data.jpa.repository.Query;
import java.util.List;

@Repository
public interface TeamRepository extends JpaRepository<Team, Long> {
    List<Team> findByCompetitionId(Long competitionId);
    List<Team> findByCompetitionDepartmentId(Long departmentId);

    @Query("SELECT t FROM Team t JOIN t.members tm WHERE tm.user.uid = :uid AND tm.role = 'CAPTAIN'")
    List<Team> findByCaptainUid(String uid);

    @Query("SELECT t.award, COUNT(t) FROM Team t WHERE t.award IS NOT NULL GROUP BY t.award")
    List<Object[]> findAwardDistribution();

    @Query("SELECT t.id, up.major FROM Team t JOIN TeamMember tm ON t.id = tm.team.id JOIN UserProfile up ON tm.user.uid = up.user.uid")
    List<Object[]> findTeamMemberMajors();

    @Query("SELECT t FROM Team t WHERE t.award IS NOT NULL")
    List<Team> findAllWinningTeams();
}
