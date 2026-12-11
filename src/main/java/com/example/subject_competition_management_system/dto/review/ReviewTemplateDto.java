package com.example.subject_competition_management_system.dto.review;

import java.util.List;

public class ReviewTemplateDto {
    private Long id;
    private Long competitionId;
    private String title;
    private List<Criterion> criteria;

    public static class Criterion {
        private String key;
        private String label;
        private Double maxScore;
        private Double weight; // New field for weighting (0.0 to 1.0)
        private String type; // SCORE, GRADE, VOTE
        private List<String> options; // For GRADE and VOTE

        // Getters and Setters
        public String getKey() { return key; }
        public void setKey(String key) { this.key = key; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
        public Double getMaxScore() { return maxScore; }
        public void setMaxScore(Double maxScore) { this.maxScore = maxScore; }
        public Double getWeight() { return weight; }
        public void setWeight(Double weight) { this.weight = weight; }
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public List<String> getOptions() { return options; }
        public void setOptions(List<String> options) { this.options = options; }
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompetitionId() { return competitionId; }
    public void setCompetitionId(Long competitionId) { this.competitionId = competitionId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public List<Criterion> getCriteria() { return criteria; }
    public void setCriteria(List<Criterion> criteria) { this.criteria = criteria; }
}
