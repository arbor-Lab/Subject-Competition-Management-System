package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.ChatGroupMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChatGroupMemberRepository extends JpaRepository<ChatGroupMember, Long> {
    List<ChatGroupMember> findByGroupId(Long groupId);
    List<ChatGroupMember> findByUserUid(String userId);
    Optional<ChatGroupMember> findByGroupIdAndUserUid(Long groupId, String userId);
    boolean existsByGroupIdAndUserUid(Long groupId, String userId);
}
