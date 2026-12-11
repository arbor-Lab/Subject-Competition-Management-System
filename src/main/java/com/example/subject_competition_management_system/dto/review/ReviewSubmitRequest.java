package com.example.subject_competition_management_system.dto.review;

import java.util.Map;

public class ReviewSubmitRequest {
    private Long workId;
    private String comment;
    private Map<String, Double> scores; // key -> score
    private Map<String, String> values; // key -> grade/vote value

    // Getters and Setters
    public Long getWorkId() {
        return workId;
    }

    public void setWorkId(Long workId) {
        this.workId = workId;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public Map<String, Double> getScores() {
        return scores;
    }

    public void setScores(Map<String, Double> scores) {
        this.scores = scores;
    }

    public Map<String, String> getValues() {
        return values;
    }

    public void setValues(Map<String, String> values) {
        this.values = values;
    }
}
