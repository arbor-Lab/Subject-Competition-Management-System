import request from '@/utils/request'

export const login = (data: any) => {
  return request({
    url: '/auth/signin',
    method: 'post',
    data
  })
}
