package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByWorkId(Long workId);
    List<Review> findByJudgeUid(String judgeId);
    Optional<Review> findByWorkIdAndJudgeUid(Long workId, String judgeId);
    
    @org.springframework.data.jpa.repository.Query("SELECT COUNT(r) > 0 FROM Review r WHERE r.work.id = :workId AND r.judge.uid = :judgeId")
    boolean existsByWorkIdAndJudgeUid(@org.springframework.data.repository.query.Param("workId") Long workId, @org.springframework.data.repository.query.Param("judgeId") String judgeId);
}
