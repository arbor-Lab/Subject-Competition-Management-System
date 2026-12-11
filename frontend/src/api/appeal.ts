import request from '@/utils/request'

export interface AppealRequest {
    workId: number
    reason: string
    fileUrl?: string
}

export interface AppealResponse {
    id: number
    workId: number
    workTitle: string
    studentId: string
    studentName: string
    reason: string
    fileUrl: string
    status: 'PENDING' | 'PROCESSING' | 'RESOLVED' | 'REJECTED'
    adminFeedback: string
    arbitratorId?: string
    arbitratorName?: string
    createTime: string
}

export const createAppeal = (data: AppealRequest) => {
    return request.post<any, AppealResponse>('/appeals', data)
}

export const remindCaptainToAppeal = (workId: number) => {
    return request.post<any, void>(`/appeals/remind/${workId}`)
}

export const getAllAppeals = () => {
    return request.get<any, AppealResponse[]>('/appeals')
}

export const getAssignedAppeals = () => {
    return request.get<any, AppealResponse[]>('/appeals/assigned')
}

export const handleAppeal = (id: number, status: string, feedback: string) => {
    return request.post<any, AppealResponse>(`/appeals/${id}/handle`, { status, feedback })
}

export const assignArbitrator = (id: number, arbitratorId: string) => {
    return request.post<any, AppealResponse>(`/appeals/${id}/assign`, { arbitratorId })
}

export const submitArbitration = (id: number, reason: string) => {
    return request.post<any, AppealResponse>(`/appeals/${id}/arbitrate`, { reason })
}
