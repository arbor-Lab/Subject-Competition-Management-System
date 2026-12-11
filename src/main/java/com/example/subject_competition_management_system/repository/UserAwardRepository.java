package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.UserAward;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface UserAwardRepository extends JpaRepository<UserAward, Long> {
    List<UserAward> findByUserUid(String userId);

    List<UserAward> findByUserUidIn(java.util.Collection<String> userIds);

    void deleteByUserUid(String userId);
}
