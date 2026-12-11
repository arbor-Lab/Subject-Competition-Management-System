package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.Tag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TagRepository extends JpaRepository<Tag, Long> {
    List<Tag> findAllByTagTypeAndStatusOrderBySortOrderAscNameZhAsc(String tagType, String status);
    List<Tag> findAllByTagTypeOrderBySortOrderAscNameZhAsc(String tagType);
    Optional<Tag> findByCode(String code);
    Optional<Tag> findByNameZhIgnoreCase(String nameZh);
    List<Tag> findByIdIn(Collection<Long> ids);
}
