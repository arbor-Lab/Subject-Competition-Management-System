import request from '@/utils/request'

export interface Notification {
    id: number
    type: string
    title: string
    content: string
    read: boolean
    targetId?: number
    createTime: string
}

export const getNotifications = () => {
    return request.get<any, Notification[]>('/notifications')
}

export const getUnreadCount = () => {
    return request.get<any, number>('/notifications/unread-count')
}

export const markAsRead = (id: number) => {
    return request.put(`/notifications/${id}/read`)
}

export const markAllAsRead = () => {
    return request.put('/notifications/read-all')
}

export const deleteNotification = (id: number) => {
    return request.delete(`/notifications/${id}`)
}

export const deleteNotifications = (ids: number[]) => {
    return request.delete('/notifications/batch', { data: ids })
}
