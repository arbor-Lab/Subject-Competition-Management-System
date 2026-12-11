package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.entity.AuditLog;
import com.example.subject_competition_management_system.repository.AuditLogRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class AuditLogService {

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Async
    public void log(String operator, String operation, String target, String details, String ipAddress) {
        AuditLog log = new AuditLog();
        log.setOperatorId(operator);
        log.setOperation(operation);
        log.setTarget(target);
        log.setDetails(details);
        log.setIpAddress(ipAddress);
        log.setCreateTime(LocalDateTime.now());
        auditLogRepository.save(log);
    }
}
