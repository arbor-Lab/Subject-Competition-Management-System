package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, String>, JpaSpecificationExecutor<User> {
    Optional<User> findByUid(String uid);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"profile", "roles"})
    @org.springframework.data.jpa.repository.Query("SELECT u FROM User u WHERE u.uid = :uid")
    Optional<User> findWithProfileByUid(String uid);

    Boolean existsByUid(String uid);
    Boolean existsByEmail(String email);

    @org.springframework.data.jpa.repository.Query("""
            SELECT DISTINCT u
            FROM User u
            JOIN u.roles r
            LEFT JOIN u.profile p
            WHERE (
                LOWER(u.uid) LIKE LOWER(CONCAT('%', :query, '%'))
                OR LOWER(COALESCE(u.nickname, '')) LIKE LOWER(CONCAT('%', :query, '%'))
                OR LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :query, '%'))
                OR LOWER(COALESCE(p.realName, '')) LIKE LOWER(CONCAT('%', :query, '%'))
            )
            AND r.roleCode = :roleCode
            """)
    java.util.List<User> searchUsers(String query, String roleCode);

    @org.springframework.data.jpa.repository.Query("SELECT u FROM User u JOIN u.roles r WHERE r.roleCode = :roleCode")
    java.util.List<User> findByRoleCode(String roleCode);

    /** 批量取用户并预取角色，避免推荐链路里逐条查 user + roles 的 N+1。 */
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"roles"})
    @org.springframework.data.jpa.repository.Query("SELECT u FROM User u WHERE u.uid IN :uids")
    java.util.List<User> findAllWithRolesByUidIn(@org.springframework.data.repository.query.Param("uids") java.util.Collection<String> uids);
}
