package com.example.subject_competition_management_system.dto.stats;

public class StatsOverviewResponse {
    private long totalUsers;
    private long totalCompetitions;
    private long totalTeams;
    private long totalWorks;

    public StatsOverviewResponse(long totalUsers, long totalCompetitions, long totalTeams, long totalWorks) {
        this.totalUsers = totalUsers;
        this.totalCompetitions = totalCompetitions;
        this.totalTeams = totalTeams;
        this.totalWorks = totalWorks;
    }

    // Getters
    public long getTotalUsers() { return totalUsers; }
    public long getTotalCompetitions() { return totalCompetitions; }
    public long getTotalTeams() { return totalTeams; }
    public long getTotalWorks() { return totalWorks; }
}
