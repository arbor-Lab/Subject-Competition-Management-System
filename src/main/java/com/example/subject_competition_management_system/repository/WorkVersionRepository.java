package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.WorkVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WorkVersionRepository extends JpaRepository<WorkVersion, Long> {
    List<WorkVersion> findByWorkIdOrderByVersionNumberDesc(Long workId);
    
    void deleteByWorkId(Long workId);
}
