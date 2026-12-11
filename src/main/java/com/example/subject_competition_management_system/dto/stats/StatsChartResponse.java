package com.example.subject_competition_management_system.dto.stats;

import java.util.Map;

public class StatsChartResponse {
    private Map<String, Long> competitionTrend; // Month -> Count
    private Map<String, Long> collegeDistribution; // College -> Count
    private Map<String, Long> awardDistribution; // Award -> Count
    private Map<String, Long> crossMajorAnalysis; // Major Combo -> Count

    // Getters and Setters
    public Map<String, Long> getCompetitionTrend() {
        return competitionTrend;
    }

    public void setCompetitionTrend(Map<String, Long> competitionTrend) {
        this.competitionTrend = competitionTrend;
    }

    public Map<String, Long> getCollegeDistribution() {
        return collegeDistribution;
    }

    public void setCollegeDistribution(Map<String, Long> collegeDistribution) {
        this.collegeDistribution = collegeDistribution;
    }

    public Map<String, Long> getAwardDistribution() {
        return awardDistribution;
    }

    public void setAwardDistribution(Map<String, Long> awardDistribution) {
        this.awardDistribution = awardDistribution;
    }

    public Map<String, Long> getCrossMajorAnalysis() {
        return crossMajorAnalysis;
    }

    public void setCrossMajorAnalysis(Map<String, Long> crossMajorAnalysis) {
        this.crossMajorAnalysis = crossMajorAnalysis;
    }
}
