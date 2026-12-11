package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.Competition;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CompetitionRepository extends JpaRepository<Competition, Long> {
    Page<Competition> findByStatus(String status, Pageable pageable);
    
    @Query(value = "SELECT DATE_FORMAT(create_time, '%Y-%m') as month, COUNT(*) as count FROM competitions GROUP BY month ORDER BY month DESC LIMIT 6", nativeQuery = true)
    List<Object[]> findMonthlyTrend();

    @Query(value = "SELECT * FROM competitions c WHERE " +
           "(:keyword IS NULL OR c.title LIKE CONCAT('%', :keyword, '%')) AND " +
           "(:status IS NULL OR c.status = :status) AND " +
           "(:deptId IS NULL OR c.department_id = :deptId) " +
           "ORDER BY " +
           "CASE " +
           "  WHEN c.status = 'REGISTRATION' THEN 1 " +
           "  WHEN c.status = 'ONGOING' THEN 2 " +
           "  WHEN c.status = 'PUBLISHED' THEN 3 " +
           "  WHEN c.status = 'PREPARING' THEN 4 " +
           "  WHEN c.status = 'REVIEWING' THEN 5 " +
           "  WHEN c.status = 'RESULT_ANNOUNCED' THEN 6 " +
           "  WHEN c.status = 'ENDED' THEN 7 " +
           "  WHEN c.status = 'CANCELLED' THEN 8 " +
           "  ELSE 9 " +
           "END ASC, " +
           "c.create_time DESC", 
           countQuery = "SELECT count(*) FROM competitions c WHERE " +
           "(:keyword IS NULL OR c.title LIKE CONCAT('%', :keyword, '%')) AND " +
           "(:status IS NULL OR c.status = :status) AND " +
           "(:deptId IS NULL OR c.department_id = :deptId)",
           nativeQuery = true)
    Page<Competition> search(String keyword, String status, Long deptId, Pageable pageable);

    @Query("SELECT c FROM Competition c WHERE " +
           "c.status <> 'ENDED' AND c.status <> 'CANCELLED' AND " +
           "(:deptId IS NULL OR c.department.id = :deptId) " +
           "ORDER BY c.createTime DESC")
    List<Competition> findActiveCompetitions(Long deptId);

    Page<Competition> findByDepartmentId(Long departmentId, Pageable pageable);

    /** 批量预取领域标签，避免按候选人/队伍逐条触发懒加载。 */
    @Query("SELECT DISTINCT c FROM Competition c LEFT JOIN FETCH c.domainTags WHERE c.id IN :ids")
    List<Competition> findAllWithDomainTagsByIdIn(@org.springframework.data.repository.query.Param("ids") java.util.Collection<Long> ids);
}
