import request from '@/utils/request'

export interface StatsOverview {
    totalUsers: number
    totalCompetitions: number
    totalTeams: number
    totalWorks: number
}

export interface StatsCharts {
    competitionTrend: Record<string, number>
    collegeDistribution: Record<string, number>
    awardDistribution: Record<string, number>
    crossMajorAnalysis: Record<string, number>
}

export interface PredictionData {
    seniorPresenceRate: number
    avgSkillCount: number
    avgTeamSize: number
    crossMajorRate: number
    winningTeamSampleSize: number
    successFactors: Record<string, number>
}

export const getStatsOverview = () => {
    return request.get<any, StatsOverview>('/statistics/overview')
}

export const getStatsCharts = () => {
    return request.get<any, StatsCharts>('/statistics/charts')
}

export const getWinningInsightsData = () => {
    return request.get<any, PredictionData>('/statistics/insights')
}
