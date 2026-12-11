package com.example.subject_competition_management_system.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "review_details", uniqueConstraints = @UniqueConstraint(columnNames = {"review_id", "item_key"}))
public class ReviewDetail {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "review_id", nullable = false)
    private Review review;

    @Column(name = "item_key", length = 50)
    private String itemKey;

    @Column(name = "item_score")
    private Double itemScore;

    @Column(name = "item_value")
    private String itemValue; // For non-numeric values like GRADE or VOTE

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Review getReview() {
        return review;
    }

    public void setReview(Review review) {
        this.review = review;
    }

    public String getItemKey() {
        return itemKey;
    }

    public void setItemKey(String itemKey) {
        this.itemKey = itemKey;
    }

    public Double getItemScore() {
        return itemScore;
    }

    public void setItemScore(Double itemScore) {
        this.itemScore = itemScore;
    }

    public String getItemValue() {
        return itemValue;
    }

    public void setItemValue(String itemValue) {
        this.itemValue = itemValue;
    }
}
