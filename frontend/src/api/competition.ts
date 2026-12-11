import request from '@/utils/request'

export const getCompetitions = (params: any) => {
  return request({
    url: '/competitions',
    method: 'get',
    params
  })
}

export const getActiveCompetitions = () => {
  return request({
    url: '/competitions/active',
    method: 'get'
  })
}

export const getCompetitionById = (id: number) => {
  return request({
    url: `/competitions/${id}`,
    method: 'get'
  })
}

export const createCompetition = (data: any) => {
  return request({
    url: '/competitions',
    method: 'post',
    data
  })
}

export const updateCompetition = (id: number, data: any) => {
  return request({
    url: `/competitions/${id}`,
    method: 'put',
    data
  })
}

export const reserveCompetition = (competitionId: number) => {
  return request({
    url: `/competitions/${competitionId}/reserve`,
    method: 'post'
  })
}

export const cancelReservation = (competitionId: number) => {
  return request({
    url: `/competitions/${competitionId}/reserve`,
    method: 'delete'
  })
}

export const getMyReservations = () => {
  return request({
    url: '/competitions/my-reservations',
    method: 'get'
  })
}

export const getMyReservedCompetitions = () => {
  return request({
    url: '/competitions/my-reserved',
    method: 'get'
  })
}

export const announceCompetitionResults = (id: number) => {
  return request({
    url: `/competitions/${id}/announce`,
    method: 'post'
  })
}

export const cancelCompetition = (id: number) => {
  return request({
    url: `/competitions/${id}/cancel`,
    method: 'post'
  })
}

export const startCompetitionReview = (id: number) => {
  return request({
    url: `/competitions/${id}/start-review`,
    method: 'post'
  })
}

export const autoScoreCompetition = (id: number) => {
  return request({
    url: `/competitions/${id}/auto-score`,
    method: 'post'
  })
}

export const getMatchingCompetitionsForMe = () => {
  return request({
    url: '/experts/match/me',
    method: 'get'
  })
}

export const getRecommendedCompetitions = () => {
  return request({
    url: '/competitions/recommend/me',
    method: 'get'
  })
}
