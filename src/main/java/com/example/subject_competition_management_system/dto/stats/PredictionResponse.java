package com.example.subject_competition_management_system.dto.stats;

import java.util.Map;

public class PredictionResponse {
    private double seniorPresenceRate; // 包含大四学生的获奖团队占比
    private double avgSkillCount; // 获奖团队平均技能数
    private double avgTeamSize; // 获奖团队平均人数
    private double crossMajorRate; // 跨专业组队获奖占比
    private long winningTeamSampleSize; // 历史获奖样本量
    private Map<String, Double> successFactors; // 核心成功因子权重分析

    public PredictionResponse() {}

    public double getSeniorPresenceRate() {
        return seniorPresenceRate;
    }

    public void setSeniorPresenceRate(double seniorPresenceRate) {
        this.seniorPresenceRate = seniorPresenceRate;
    }

    public double getAvgSkillCount() {
        return avgSkillCount;
    }

    public void setAvgSkillCount(double avgSkillCount) {
        this.avgSkillCount = avgSkillCount;
    }

    public double getAvgTeamSize() {
        return avgTeamSize;
    }

    public void setAvgTeamSize(double avgTeamSize) {
        this.avgTeamSize = avgTeamSize;
    }

    public double getCrossMajorRate() {
        return crossMajorRate;
    }

    public void setCrossMajorRate(double crossMajorRate) {
        this.crossMajorRate = crossMajorRate;
    }

    public long getWinningTeamSampleSize() {
        return winningTeamSampleSize;
    }

    public void setWinningTeamSampleSize(long winningTeamSampleSize) {
        this.winningTeamSampleSize = winningTeamSampleSize;
    }

    public Map<String, Double> getSuccessFactors() {
        return successFactors;
    }

    public void setSuccessFactors(Map<String, Double> successFactors) {
        this.successFactors = successFactors;
    }
}
