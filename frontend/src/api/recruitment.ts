import request from '@/utils/request'

export interface Recruitment {
    id: number
    teamId: number
    teamName: string
    captainId?: number
    captainName?: string
    captainAvatar?: string
    captainRoles?: string[]
    competitionTitle: string
    requirementDesc: string
    requiredTags: string[]
    status: number
    createTime: string
    registrationClosed?: boolean
}

export interface CreateRecruitmentRequest {
    teamId: number
    requirementDesc: string
    requiredTags: string[]
}

export const getRecruitments = (competitionId?: number) => {
    return request.get<any, Recruitment[]>('/recruitments', { params: { competitionId } })
}

export const createRecruitment = (data: CreateRecruitmentRequest) => {
    return request.post<any, Recruitment>('/recruitments', data)
}
