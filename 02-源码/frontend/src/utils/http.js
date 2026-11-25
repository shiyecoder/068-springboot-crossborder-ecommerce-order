import axios from 'axios'
import { ElMessage } from 'element-plus'

/**
 * 统一 http 客户端。
 * 后端统一返回 { code, message, data }，这里直接把 data 交给页面，
 * code!==0 时弹出后端给的业务提示（例如「库存不足」「越级流转」）。
 */
const http = axios.create({ baseURL: '/api', timeout: 30000 })

http.interceptors.request.use((cfg) => {
  const token = localStorage.getItem('cb_token')
  if (token) cfg.headers.Authorization = 'Bearer ' + token
  return cfg
})

http.interceptors.response.use(
  (res) => {
    const body = res.data
    if (body && typeof body.code !== 'undefined') {
      if (body.code === 0) return body.data
      if (body.code === 401) {
        localStorage.removeItem('cb_token')
        ElMessage.error('登录已过期，请重新登录')
        setTimeout(() => { window.location.href = '/login' }, 600)
        return Promise.reject(new Error(body.message))
      }
      ElMessage.error(body.message || '操作失败')
      return Promise.reject(new Error(body.message || '操作失败'))
    }
    return body
  },
  (err) => {
    const msg = err?.response?.status === 403
      ? '没有该操作的权限'
      : (err?.response?.data?.message || '网络异常，请稍后重试')
    ElMessage.error(msg)
    return Promise.reject(err)
  }
)

export default http
