import axios from 'axios'
import { ElMessage } from 'element-plus'

const http = axios.create({ baseURL: '/api', timeout: 30000 })

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('cp_token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  const storeId = localStorage.getItem('cp_store')
  if (storeId && Number(storeId) > 0) config.headers['X-Store-Id'] = storeId
  return config
})

http.interceptors.response.use(
  (res) => {
    const body = res.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 0) return body.data
      if (body.code === 401) {
        localStorage.removeItem('cp_token')
        if (!location.hash.startsWith('#/login')) location.hash = '#/login'
      }
      ElMessage.error(body.message || '请求失败')
      return Promise.reject(body)
    }
    return body
  },
  (err) => {
    const status = err?.response?.status
    if (status === 401) {
      localStorage.removeItem('cp_token')
      if (!location.hash.startsWith('#/login')) location.hash = '#/login'
      ElMessage.error('登录已过期，请重新登录')
    } else {
      ElMessage.error(err?.response?.data?.message || err.message || '网络异常')
    }
    return Promise.reject(err)
  }
)

export default http
