package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.ReviewDetail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReviewDetailRepository extends JpaRepository<ReviewDetail, Long> {
    List<ReviewDetail> findByReviewId(Long reviewId);
}
