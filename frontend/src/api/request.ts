import axios from 'axios'
import { ElMessage } from 'element-plus'

const service = axios.create({ baseURL: '/api', timeout: 60000 })

let refreshing = false

export function clearAuth() {
  localStorage.removeItem('accessToken')
  localStorage.removeItem('refreshToken')
}

function redirectLogin() {
  clearAuth()
  if (!location.pathname.startsWith('/login')) {
    location.href = '/login'
  }
}

service.interceptors.request.use((config) => {
  const token = localStorage.getItem('accessToken')
  if (token) {
    config.headers = config.headers || {}
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

service.interceptors.response.use(
  (resp) => {
    const contentType = String(resp.headers['content-type'] || '')
    if (resp.config.responseType === 'blob' || !contentType.includes('application/json')) {
      return resp
    }
    const body = resp.data
    if (body && body.code === 200) {
      return body
    }
    if (body && body.code === 401) {
      redirectLogin()
      return Promise.reject(new Error(body.msg || '登录已失效'))
    }
    ElMessage.error(body?.msg || '请求失败')
    return Promise.reject(new Error(body?.msg || '请求失败'))
  },
  async (error) => {
    const response = error.response
    const config = error.config || {}
    if (response?.status === 401 && !config._retry) {
      const refreshToken = localStorage.getItem('refreshToken')
      if (refreshToken && !refreshing) {
        refreshing = true
        try {
          const res = await axios.post('/api/auth/refresh', { refreshToken })
          const token = res.data?.data?.accessToken
          if (token) {
            localStorage.setItem('accessToken', token)
            config._retry = true
            config.headers.Authorization = `Bearer ${token}`
            return service(config)
          }
        } catch {
          // fall through to logout
        } finally {
          refreshing = false
        }
      }
      ElMessage.error('登录状态已失效，请重新登录')
      redirectLogin()
      return Promise.reject(error)
    }
    if (response?.status === 403) {
      ElMessage.error(response.data?.msg || '没有权限执行该操作')
    } else if (!response) {
      ElMessage.error('网络异常，请检查后端服务是否启动')
    } else {
      ElMessage.error(response.data?.msg || `请求失败（${response.status}）`)
    }
    return Promise.reject(error)
  }
)

export async function downloadFile(url: string, fallbackName: string, params?: Record<string, any>) {
  const res: any = await service.get(url, { params, responseType: 'blob' })
  const disposition = String(res.headers['content-disposition'] || '')
  let name = fallbackName
  const match = disposition.match(/filename\*=UTF-8''([^;]+)/i)
  if (match) {
    try {
      name = decodeURIComponent(match[1])
    } catch {
      name = match[1]
    }
  }
  const blob = new Blob([res.data])
  const link = document.createElement('a')
  link.href = URL.createObjectURL(blob)
  link.download = name
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(link.href)
}

export default service