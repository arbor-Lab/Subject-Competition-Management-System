package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.TeamApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TeamApplicationRepository extends JpaRepository<TeamApplication, Long> {
    List<TeamApplication> findByTeamId(Long teamId);
    List<TeamApplication> findByUserUid(String uid);
    List<TeamApplication> findByUserUidAndTeam_Competition_IdAndStatus(String uid, Long competitionId, String status);
}
