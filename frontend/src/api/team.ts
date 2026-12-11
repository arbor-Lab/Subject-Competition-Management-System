import request from '@/utils/request'
import type { TagLite } from './tags'

export interface Recruitment {
    id: number
    teamId: number
    teamName: string
    captainUid?: string
    captainName?: string
    captainAvatar?: string
    captainRoles?: string[]
    requirementDesc: string
    requiredTags: string[]
    requiredCapabilities?: TagLite[]
    status: number
    createTime: string
    competitionTitle?: string
    competitionId?: number
    registrationClosed?: boolean
}

export const createTeam = (data: any) => {
  return request({
    url: '/teams',
    method: 'post',
    data
  })
}

export const getTeamsByCompetition = (competitionId: number, includeEnded: boolean = false) => {
  return request({
    url: `/teams/competition/${competitionId}`,
    method: 'get',
    params: { includeEnded }
  })
}

export const getMyTeams = (includeEnded: boolean = false) => {
  return request<any, any[]>({
    url: '/teams/my',
    method: 'get',
    params: { includeEnded }
  })
}

export const joinTeam = (teamId: number) => {
  return request({
    url: `/teams/${teamId}/join`,
    method: 'post'
  })
}

export const leaveTeam = (teamId: number) => {
    return request({
        url: `/teams/${teamId}/leave`,
        method: 'post'
    })
}

export const dissolveTeam = (teamId: number) => {
    return request({
        url: `/teams/${teamId}/dissolve`,
        method: 'post'
    })
}

export const applyToTeam = (teamId: number, message: string) => {
  return request({
    url: `/teams/${teamId}/apply`,
    method: 'post',
    data: { message }
  })
}

// Recruitments
export const getRecruitments = (competitionId?: number, tag?: string) => {
    return request<any, Recruitment[]>({
        url: '/recruitments',
        method: 'get',
        params: { competitionId, tag }
    })
}

export const getMyRecruitments = () => {
    return request<any, Recruitment[]>({
        url: '/recruitments/my',
        method: 'get'
    })
}

export const stopRecruitment = (teamId: number) => {
    return request({
        url: `/recruitments/${teamId}/stop`,
        method: 'post'
    })
}

export const stopRecruitmentById = (recruitmentId: number) => {
    return request({
        url: `/recruitments/stop/${recruitmentId}`,
        method: 'post'
    })
}

export const createRecruitment = (data: any) => {
    return request({
        url: '/recruitments',
        method: 'post',
        data
    })
}

export const getAllTeams = () => {
    return request<any, any[]>({
        url: '/teams/all',
        method: 'get'
    })
}

export const batchUpdateTeamStatus = (data: { ids: number[], status: string }) => {
    return request({
        url: '/admin/teams/batch-status',
        method: 'post',
        data
    })
}

export const kickMember = (teamId: number, uid: string) => {
    return request({
        url: `/teams/${teamId}/members/${uid}`,
        method: 'delete'
    })
}

export const inviteUser = (teamId: number, uid: string) => {
    return request({
        url: `/teams/${teamId}/invite`,
        method: 'post',
        data: { uid }
    })
}

export const handleApplication = (applicationId: number, accept: boolean) => {
    return request({
        url: `/teams/applications/${applicationId}/handle`,
        method: 'post',
        data: { accept }
    })
}

export const respondToInvitation = (applicationId: number, accept: boolean) => {
    return request({
        url: `/teams/applications/${applicationId}/respond`,
        method: 'post',
        data: { accept }
    })
}

export const transferCaptain = (teamId: number, newCaptainUid: string) => {
    return request({
        url: `/teams/${teamId}/transfer/${newCaptainUid}`,
        method: 'post'
    })
}

export const updateTeam = (teamId: number, data: any) => {
    return request({
        url: `/teams/${teamId}`,
        method: 'put',
        data
    })
}

export const submitTeamRegistration = (teamId: number) => {
    return request({
        url: `/teams/${teamId}/register`,
        method: 'post'
    })
}

export const searchUsersToInvite = (query: string, role?: string) => {
    return request<any, any[]>({
        url: '/teams/users/search',
        method: 'get',
        params: { query, role }
    })
}

export const getFriendsToInvite = (role?: string) => {
    return request<any, any[]>({
        url: '/teams/users/friends',
        method: 'get',
        params: { role }
    })
}



export const getTeamApplications = (teamId: number) => {
    return request<any, any[]>({
        url: `/teams/${teamId}/applications`,
        method: 'get'
    })
}
