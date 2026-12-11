import request from '@/utils/request'

export const submitWork = (data: any) => {
  return request({
    url: '/works',
    method: 'post',
    data
  })
}

export const getWorksByCompetition = (competitionId: number) => {
  return request({
    url: `/works/competition/${competitionId}`,
    method: 'get'
  })
}

export const getWorkById = (workId: number) => {
  return request({
    url: `/works/${workId}`,
    method: 'get'
  })
}

export const gradeWork = (workId: number, data: any) => {
  return request({
    url: `/works/${workId}/grade`,
    method: 'post',
    data
  })
}

export const setFinalVersion = (workId: number, versionId: number) => {
  return request({
    url: `/works/${workId}/versions/${versionId}/set-final`,
    method: 'post'
  })
}

export const rollbackVersion = (workId: number, versionId: number) => {
  return request({
    url: `/works/${workId}/versions/${versionId}/rollback`,
    method: 'post'
  })
}
