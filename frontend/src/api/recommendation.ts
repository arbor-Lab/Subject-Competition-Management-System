import request from '@/utils/request'

export interface TeammateRecommendationResponse {
  user: any
  matchScore: number
  matchReasons: string[]
}

export const getRecommendedTeammates = (recruitmentId: number) => {
  return request<any, TeammateRecommendationResponse[]>({
    url: `/recommendations/teammates/${recruitmentId}`,
    method: 'get'
  })
}

export const getRecommendedAdvisors = (recruitmentId?: number, teamId?: number) => {
  const params: any = {}
  if (teamId) params.teamId = teamId
  return request<any, any[]>({
    url: recruitmentId ? `/recommendations/advisors/${recruitmentId}` : '/recommendations/advisors',
    method: 'get',
    params: Object.keys(params).length ? params : undefined,
    timeout: 30000  // 推荐算法需加载教师画像，允许更长超时
  })
}

export const getRecommendedCompetitions = () => {
  return request<any, any[]>({
    url: '/recommendations/competitions',
    method: 'get'
  })
}
