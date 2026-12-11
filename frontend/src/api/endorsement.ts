import request from '@/utils/request'

export function endorseSkill(data: { recipientId: string, skillTag: string, competitionId: number, comment?: string }) {
    return request({
        url: '/api/endorsements',
        method: 'post',
        data
    })
}
