package com.example.subject_competition_management_system.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "review_templates")
public class ReviewTemplate {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "competition_id", nullable = false)
    private Competition competition;

    @Column(length = 100)
    private String title;

    @OneToMany(mappedBy = "template", cascade = CascadeType.ALL, orphanRemoval = true)
    private java.util.List<ReviewTemplateCriteria> criteria = new java.util.ArrayList<>();

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Competition getCompetition() {
        return competition;
    }

    public void setCompetition(Competition competition) {
        this.competition = competition;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public java.util.List<ReviewTemplateCriteria> getCriteria() {
        return criteria;
    }

    public void setCriteria(java.util.List<ReviewTemplateCriteria> criteria) {
        this.criteria = criteria;
    }
}
