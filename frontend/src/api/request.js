/**
 * 统一的请求入口
 * 所有页面都用 request，不再各自写后端地址
 *
 * - baseURL 是 /api：由 vite.config.js 的 proxy 转发到 http://localhost:8080/api
 * - 请求头带上当前操作人编号，方便在浏览器「网络」面板里核对是谁在操作
 * - 后端业务错误体是 { ok:false, message:'中文提示' }，统一挂到 error.message，
 *   页面里直接 alert(e.message) 就能看到人话
 */
import axios from 'axios'

const request = axios.create({
  baseURL: '/api'
})

request.interceptors.request.use(config => {
  const raw = localStorage.getItem('currentMember')
  if (raw) {
    try {
      config.headers['X-Operator-Id'] = JSON.parse(raw).memberId
    } catch (e) { /* 本地存坏了就忽略，不影响请求 */ }
  }
  return config
})

request.interceptors.response.use(
  response => response,
  error => {
    const data = error.response?.data
    const msg = data?.message || data?.detail
    if (msg) error.message = msg
    return Promise.reject(error)
  }
)

export default request
