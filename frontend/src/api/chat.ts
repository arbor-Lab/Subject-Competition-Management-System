import request from '@/utils/request'

export const sendMessage = (data: { receiverId?: string, groupId?: number, content: string, replyToId?: number }) => {
    return request({
        url: '/chat/send',
        method: 'post',
        data
    })
}

export const recallMessage = (messageId: number) => {
    return request({
        url: `/chat/recall/${messageId}`,
        method: 'post'
    })
}

export const getChatHistory = (otherUserId: string) => {
    return request<any, any[]>({
        url: `/chat/history/${otherUserId}`,
        method: 'get'
    })
}

export const getGroupChatHistory = (groupId: number) => {
    return request<any, any[]>({
        url: `/chat/history/group/${groupId}`,
        method: 'get'
    })
}

export const markAsRead = (contactId: string | number, type: 'USER' | 'GROUP' = 'USER') => {
    return request({
        url: `/chat/read/${contactId}`,
        method: 'post',
        params: { type }
    })
}

export const getChatContacts = () => {
    return request<any, any[]>({
        url: '/chat/contacts',
        method: 'get'
    })
}

export const getChatUnreadCount = () => {
    return request<any, number>({
        url: '/chat/unread-count',
        method: 'get'
    })
}

export const toggleTop = (contactId: string | number, type: 'USER' | 'GROUP') => {
    return request({
        url: `/chat/settings/top/${contactId}`,
        method: 'post',
        params: { type }
    })
}

export const toggleMute = (contactId: string | number, type: 'USER' | 'GROUP') => {
    return request({
        url: `/chat/settings/mute/${contactId}`,
        method: 'post',
        params: { type }
    })
}

export const toggleBlacklist = (friendId: string) => {
    return request({
        url: `/chat/settings/blacklist/${friendId}`,
        method: 'post'
    })
}

export const clearChatHistory = (contactId: string | number, type: 'USER' | 'GROUP') => {
    return request({
        url: `/chat/settings/history/${contactId}`,
        method: 'delete',
        params: { type }
    })
}

export const createGroupFromTeam = (teamId: number) => {
    return request({
        url: `/chat/group/create-from-team/${teamId}`,
        method: 'post'
    })
}

export const createGroup = (name: string, memberIds: string[]) => {
    return request({
        url: '/chat/group/create',
        method: 'post',
        data: {
            name,
            memberIds
        }
    })
}

export const remindCaptainToCreateGroup = (teamId: number) => {
    return request({
        url: `/chat/group/remind-create/${teamId}`,
        method: 'post'
    })
}

export const updateGroupInfo = (groupId: number, data: { name?: string, avatar?: string }) => {
    return request({
        url: `/chat/group/update/${groupId}`,
        method: 'post',
        data
    })
}

export const updateGroupReminders = (groupId: number, reminders: { regStart?: string, regEnd?: string, compStart?: string, compEnd?: string }) => {
    return request({
        url: `/chat/group/reminders/${groupId}`,
        method: 'post',
        data: reminders
    })
}

export const getGroupMembers = (groupId: number) => {
    return request<any, any[]>({
        url: `/chat/group/members/${groupId}`,
        method: 'get'
    })
}

export const inviteToGroup = (groupId: number, userIds: string[]) => {
    return request({
        url: `/chat/group/${groupId}/invite`,
        method: 'post',
        data: userIds
    })
}

export const kickFromGroup = (groupId: number, userId: string) => {
    return request({
        url: `/chat/group/${groupId}/kick/${userId}`,
        method: 'post'
    })
}

export const quitGroup = (groupId: number) => {
    return request({
        url: `/chat/group/${groupId}/quit`,
        method: 'post'
    })
}

export const dissolveGroup = (groupId: number) => {
    return request({
        url: `/chat/group/${groupId}`,
        method: 'delete'
    })
}
