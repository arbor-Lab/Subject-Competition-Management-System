import request from '@/utils/request'

export const sendFriendRequest = (userId: string, message?: string) => {
    return request({
        url: `/friends/request/${userId}`,
        method: 'post',
        params: { message }
    })
}

export const respondToRequest = (requestId: number, accept: boolean) => {
    return request({
        url: `/friends/respond/${requestId}`,
        method: 'post',
        params: { accept }
    })
}

export const getFriends = () => {
    return request({
        url: '/friends/list',
        method: 'get'
    })
}

export const getPendingRequests = () => {
    return request({
        url: '/friends/requests',
        method: 'get'
    })
}

export const getRecommendedFriends = () => {
    return request({
        url: '/friends/recommendations',
        method: 'get'
    })
}

export const getFriendshipStatus = (userId: string) => {
    return request({
        url: `/friends/status/${userId}`,
        method: 'get'
    })
}
