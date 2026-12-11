package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.ChatGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChatGroupRepository extends JpaRepository<ChatGroup, Long> {
    Optional<ChatGroup> findByTeamId(Long teamId);
    List<ChatGroup> findByTeamIsNotNull();
}
