package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByUserUidAndIsDeletedFalseOrderByCreateTimeDesc(String userId);
    Page<Notification> findByUserUidAndIsDeletedFalseOrderByCreateTimeDesc(String userId, Pageable pageable);
    long countByUserUidAndIsReadFalseAndIsDeletedFalse(String userId);
    List<Notification> findByCreateTimeBefore(LocalDateTime time);
}
