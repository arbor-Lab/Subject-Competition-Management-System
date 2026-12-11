package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserProfileRepository extends JpaRepository<UserProfile, String> {
    java.util.Optional<UserProfile> findByUserId(String userId);

    /** 候选池在数据库侧按角色过滤，只拉取目标角色的档案；预取 user 避免 @OneToOne EAGER 逐条回查。 */
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"user", "department"})
    @Query("SELECT p FROM UserProfile p JOIN p.user u JOIN u.roles r WHERE r.roleCode = :roleCode")
    List<UserProfile> findByRoleCode(@Param("roleCode") String roleCode);

    /** 同上，并排除已在队伍中的用户；预取 user 避免 @OneToOne EAGER 逐条回查。 */
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"user", "department"})
    @Query("SELECT p FROM UserProfile p JOIN p.user u JOIN u.roles r " +
            "WHERE r.roleCode = :roleCode AND p.userId NOT IN :excludedUserIds")
    List<UserProfile> findByRoleCodeExcludingUserIds(@Param("roleCode") String roleCode,
                                                     @Param("excludedUserIds") java.util.Collection<String> excludedUserIds);

    /** 批量预取评审领域，替代按教师逐条懒加载。 */
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"reviewDomains"})
    @Query("SELECT DISTINCT p FROM UserProfile p WHERE p.userId IN :ids")
    List<UserProfile> findAllWithReviewDomainsByIdIn(@Param("ids") java.util.Collection<String> ids);

    @Query("SELECT d.college, COUNT(u) FROM UserProfile u JOIN u.department d WHERE d.college IS NOT NULL GROUP BY d.college")
    List<Object[]> findCollegeDistribution();
}
