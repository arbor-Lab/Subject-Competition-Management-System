package com.example.subject_competition_management_system.dto.recommendation;

import com.example.subject_competition_management_system.dto.admin.UserResponse;
import java.util.List;

public class TeammateRecommendationResponse {
    private UserResponse user;
    private double matchScore; // Percentage 0-100
    private List<String> matchReasons;

    public TeammateRecommendationResponse() {}

    public TeammateRecommendationResponse(UserResponse user, double matchScore, List<String> matchReasons) {
        this.user = user;
        this.matchScore = matchScore;
        this.matchReasons = matchReasons;
    }

    public UserResponse getUser() {
        return user;
    }

    public void setUser(UserResponse user) {
        this.user = user;
    }

    public double getMatchScore() {
        return matchScore;
    }

    public void setMatchScore(double matchScore) {
        this.matchScore = matchScore;
    }

    public List<String> getMatchReasons() {
        return matchReasons;
    }

    public void setMatchReasons(List<String> matchReasons) {
        this.matchReasons = matchReasons;
    }
}
