import request from '@/utils/request'

export const getMatchingExperts = (competitionId: number) => {
  return request({
    url: `/experts/match/competition/${competitionId}`,
    method: 'get'
  })
}

export const getMatchingCompetitions = () => {
  return request({
    url: '/experts/match/me',
    method: 'get'
  })
}
