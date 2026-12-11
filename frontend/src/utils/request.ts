import axios from 'axios'
import router from '@/router'
import { clearStoredUser, getStoredUser } from '@/utils/authStorage'

const service = axios.create({
  baseURL: '/api', // Backend URL via proxy
  timeout: 5000
})

service.interceptors.request.use(
  (config) => {
    const user = getStoredUser()

    if (user && user.token) {
      console.log('Attaching token:', user.token.substring(0, 10) + '...')
      config.headers['Authorization'] = 'Bearer ' + user.token
    } else {
        console.log('No token found in browser storage')
    }
    return config
  },
  (error) => {
    return Promise.reject(error)
  }
)

service.interceptors.response.use(
  (response) => {
    return response.data
  },
  (error) => {
    if (error.response && error.response.status === 401) {
        if (router.currentRoute.value.path !== '/login') {
            console.warn('401 Unauthorized received. Logging out.')
            clearStoredUser()
            router.push('/login')
        }
    }
    const message = error.response?.data?.message || error.message || 'Error'
    const enhancedError = new Error(message)
    // @ts-ignore
    enhancedError.response = error.response
    return Promise.reject(enhancedError)
  }
)

export default service
