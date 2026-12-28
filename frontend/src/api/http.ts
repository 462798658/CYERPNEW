import axios from 'axios'
import { ElMessage } from 'element-plus'

const http = axios.create({ baseURL: '/api', timeout: 20000 })

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('cp_token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  const storeId = localStorage.getItem('cp_store')
  if (storeId && storeId !== '0') config.headers['X-Store-Id'] = storeId
  return config
})

http.interceptors.response.use(
  (res) => {
    const body = res.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 0) return body.data
      if (body.code === 401) {
        localStorage.removeItem('cp_token')
        if (!location.hash.includes('/login')) location.hash = '#/login'
      }
      ElMessage.error(body.message || '请求失败')
      return Promise.reject(new Error(body.message || '请求失败'))
    }
    return body
  },
  (err) => {
    const status = err?.response?.status
    const msg = err?.response?.data?.message || (status === 401 ? '登录已失效' : '网络异常，请稍后重试')
    ElMessage.error(msg)
    if (status === 401) {
      localStorage.removeItem('cp_token')
      location.hash = '#/login'
    }
    return Promise.reject(err)
  }
)

export default http
