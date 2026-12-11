package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.CompetitionReservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompetitionReservationRepository extends JpaRepository<CompetitionReservation, Long> {
    Optional<CompetitionReservation> findByCompetitionIdAndUserUid(Long competitionId, String userUid);
    List<CompetitionReservation> findByCompetitionId(Long competitionId);
    List<CompetitionReservation> findByUserUidOrderByCreateTimeDesc(String userUid);
    void deleteByCompetitionIdAndUserUid(Long competitionId, String userUid);
}
