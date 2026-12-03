import axios from 'axios'
import { ElMessage } from 'element-plus'
import { auth } from '../store/auth'

const request = axios.create({
  baseURL: '/api',
  timeout: 10000
})

request.interceptors.request.use((config) => {
  if (auth.token) {
    config.headers.Authorization = `Bearer ${auth.token}`
  }
  return config
})

request.interceptors.response.use(
  (response) => response.data,
  (error) => {
    const status = error.response?.status
    const message = error.response?.data?.message || error.message

    if (status === 401) {
      auth.reset()
      if (!location.pathname.startsWith('/login')) {
        location.href = '/login'
      }
      ElMessage.error(message || '登录已过期')
    } else if (status === 403) {
      ElMessage.error(message || '无权限')
    } else {
      ElMessage.error(message || '请求失败')
    }
    return Promise.reject(error)
  }
)

export const api = {
  login: (data) => request.post('/auth/login', data),
  me: () => request.get('/auth/me'),
  listUsers: () => request.get('/users'),
  getUser: (id) => request.get(`/users/${id}`),
  createUser: (data) => request.post('/users', data),
  updateUser: (data) => request.put('/users', data),
  deleteUser: (id) => request.delete(`/users/${id}`)
}

export default request
