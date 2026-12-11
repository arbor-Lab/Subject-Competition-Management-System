import request from '@/utils/request'

export const getUserProfile = () => {
  return request({
    url: '/users/me',
    method: 'get'
  })
}

export const updateUserProfile = (data: any) => {
  return request({
    url: '/users/me',
    method: 'put',
    data
  })
}

export const getPublicProfile = (uid: string) => {
    return request({
        url: `/users/${uid}/profile`,
        method: 'get'
    })
}

export const getUserCard = (uid: string) => {
    return request({
        url: `/users/${uid}/card`,
        method: 'get'
    })
}

export const getEarnedAwards = () => {
    return request<any, string[]>({
        url: '/users/me/earned-awards',
        method: 'get'
    })
}

export const changePassword = (data: any) => {
  return request({
    url: '/users/me/change-password',
    method: 'post',
    data
  })
}

export const uploadFile = (formData: FormData) => {
  return request({
    url: '/files/upload',
    method: 'post',
    data: formData,
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  })
}

export const getUsers = (params: any) => {
    return request({
        url: '/admin/users',
        method: 'get',
        params
    })
}
