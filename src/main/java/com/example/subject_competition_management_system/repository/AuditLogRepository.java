package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    List<AuditLog> findByOperatorIdOrderByCreateTimeDesc(String operatorId);
}
