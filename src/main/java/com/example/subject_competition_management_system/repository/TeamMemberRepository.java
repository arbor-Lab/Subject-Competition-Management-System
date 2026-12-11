package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.TeamMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TeamMemberRepository extends JpaRepository<TeamMember, Long> {
    List<TeamMember> findByTeamId(Long teamId);
    List<TeamMember> findByUserUid(String uid);
    Optional<TeamMember> findByTeamIdAndUserUid(Long teamId, String uid);

    /** 统计队员（默认排除指导老师），用于入队前的人数上限校验。 */
    long countByTeamIdAndRoleNot(Long teamId, String role);

    long countByTeamId(Long teamId);

    /** 批量取成员关系并预取队伍与竞赛，避免按候选人逐条查。 */
    @Query("SELECT tm FROM TeamMember tm JOIN FETCH tm.team t JOIN FETCH t.competition c WHERE tm.user.uid IN :uids")
    List<TeamMember> findByUserUidInWithTeamAndCompetition(@org.springframework.data.repository.query.Param("uids") java.util.Collection<String> uids);
    Optional<TeamMember> findByTeamIdAndRole(Long teamId, String role);
    
    @Query("SELECT COUNT(tm) > 0 FROM TeamMember tm WHERE tm.team.competition.id = :competitionId AND tm.team.id IN (SELECT tm2.team.id FROM TeamMember tm2 WHERE tm2.user.uid = :user1Id) AND tm.user.uid = :user2Id")
    boolean existsByCompetitionIdAndTwoUsers(Long competitionId, String user1Id, String user2Id);
}
