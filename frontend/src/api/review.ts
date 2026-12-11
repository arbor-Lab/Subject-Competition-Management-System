import request from '@/utils/request'

export interface ReviewTemplate {
    id: number
    competitionId: number
    title: string
    criteria: Criterion[]
}

export interface Criterion {
    key: string
    label: string
    maxScore: number
    weight?: number // Weighting factor (0-1 or 0-100)
    type: 'SCORE' | 'GRADE' | 'VOTE'
    options?: string[]
}

export interface ReviewSubmitRequest {
    workId: number
    comment: string
    scores: Record<string, number>
    values: Record<string, string>
}

export interface ReviewResponse {
    id: number
    judgeNickname: string
    score: number
    comment: string
    scores: Record<string, number>
    values: Record<string, string>
}

export const getTemplate = (competitionId: number) => {
    return request.get<any, ReviewTemplate>(`/review-templates/competition/${competitionId}`)
}

export const submitReview = (data: ReviewSubmitRequest) => {
    return request.post('/reviews', data)
}

export const getPublicReviewsByWork = (workId: number) => {
    return request.get<any, ReviewResponse[]>(`/reviews/work/${workId}/public`)
}

export const robotOneClickReview = (competitionId: number) => {
    return request.post(`/reviews/robot/one-click/${competitionId}`)
}
