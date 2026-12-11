package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.Appeal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AppealRepository extends JpaRepository<Appeal, Long> {
    List<Appeal> findByStudentUid(String studentUid);
    List<Appeal> findByWorkId(Long workId);
    List<Appeal> findByArbitratorUidOrderByCreateTimeDesc(String arbitratorUid);
}
