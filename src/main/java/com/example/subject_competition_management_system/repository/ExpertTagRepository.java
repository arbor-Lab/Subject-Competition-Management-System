package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.ExpertTag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ExpertTagRepository extends JpaRepository<ExpertTag, Long> {
    List<ExpertTag> findAllByGroupNameOrderByNameAsc(String groupName);
    Optional<ExpertTag> findByName(String name);
    Optional<ExpertTag> findByNameIgnoreCase(String name);
    List<ExpertTag> findByNameIn(Collection<String> names);
}
