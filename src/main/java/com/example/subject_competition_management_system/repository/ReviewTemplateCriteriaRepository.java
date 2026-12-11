package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.ReviewTemplateCriteria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ReviewTemplateCriteriaRepository extends JpaRepository<ReviewTemplateCriteria, Long> {
    List<ReviewTemplateCriteria> findByTemplateId(Long templateId);
}
