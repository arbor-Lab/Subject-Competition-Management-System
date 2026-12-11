package com.example.subject_competition_management_system.dto.review;

import java.util.Map;

public class ReviewResponse {
    private Long id;
    private String judgeNickname;
    private Double score;
    private String comment;
    private Map<String, Double> scores;
    private Map<String, String> values;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getJudgeNickname() {
        return judgeNickname;
    }

    public void setJudgeNickname(String judgeNickname) {
        this.judgeNickname = judgeNickname;
    }

    public Double getScore() {
        return score;
    }

    public void setScore(Double score) {
        this.score = score;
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
