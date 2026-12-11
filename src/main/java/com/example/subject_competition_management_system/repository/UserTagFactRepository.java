package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.UserTagFact;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserTagFactRepository extends JpaRepository<UserTagFact, Long> {
    List<UserTagFact> findByUserUid(String userUid);

    /** 批量取标签事实并预取能力标签，替代候选循环内的逐用户查询。 */
    @EntityGraph(attributePaths = {"capability"})
    List<UserTagFact> findByUserUidIn(Collection<String> userUids);
    List<UserTagFact> findByUserUidAndCapabilityIdIn(String userUid, Collection<Long> capabilityIds);
    Optional<UserTagFact> findByUserUidAndCapabilityIdAndSource(String userUid, Long capabilityId, String source);
    void deleteByUserUidAndSource(String userUid, String source);
    void deleteByUserUidAndCapabilityIdInAndSource(String userUid, Collection<Long> capabilityIds, String source);
}
