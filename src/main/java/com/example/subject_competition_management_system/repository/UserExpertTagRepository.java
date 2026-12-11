package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.UserExpertTag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserExpertTagRepository extends JpaRepository<UserExpertTag, UserExpertTag.UserExpertTagId> {
    List<UserExpertTag> findByUserUid(String userUid);

    /** 批量取专家标签并预取标签实体。 */
    @Query("SELECT u FROM UserExpertTag u JOIN FETCH u.expertTag WHERE u.id.userId IN :userIds")
    List<UserExpertTag> findByUserIdInWithExpertTag(@Param("userIds") java.util.Collection<String> userIds);

    @Modifying
    @Query("DELETE FROM UserExpertTag u WHERE u.user.uid = :userId AND u.expertTag.id IN :tagIds")
    void deleteByUserUidAndExpertTagIds(@Param("userId") String userId, @Param("tagIds") List<Long> tagIds);

    @Modifying
    @Query(
            value = """
                    INSERT INTO user_expert_tags (user_id, tag_id, level, xp, last_earned_time)
                    VALUES (:userId, :tagId, 1, 0, CURRENT_TIMESTAMP)
                    """,
            nativeQuery = true
    )
    void insertUserExpertTag(@Param("userId") String userId, @Param("tagId") Long tagId);
}
