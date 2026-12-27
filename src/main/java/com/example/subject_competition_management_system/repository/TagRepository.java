package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.Tag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TagRepository extends JpaRepository<Tag, Long> {
    List<Tag> findAllByTagTypeAndStatusOrderBySortOrderAscNameZhAsc(String tagType, String status);
    @Query("SELECT DISTINCT t FROM Tag t LEFT JOIN FETCH t.capabilityTags WHERE t.tagType = :tagType AND t.status = :status ORDER BY t.sortOrder ASC, t.nameZh ASC")
    List<Tag> findActiveByTagTypeWithCapabilities(@Param("tagType") String tagType, @Param("status") String status);
    List<Tag> findAllByTagTypeOrderBySortOrderAscNameZhAsc(String tagType);
    Optional<Tag> findByCode(String code);
    Optional<Tag> findByNameZhIgnoreCase(String nameZh);
    List<Tag> findByIdIn(Collection<Long> ids);
}
