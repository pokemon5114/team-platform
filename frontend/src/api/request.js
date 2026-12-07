import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'

const request = axios.create({
  baseURL: '/api/v1',
  timeout: 15000,
})

request.interceptors.request.use(config => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = 'Bearer ' + token
  }
  return config
})

request.interceptors.response.use(
  response => {
    const body = response.data
    if (body.code !== 200) {
      if (body.code === 401) {
        localStorage.removeItem('token')
        localStorage.removeItem('user')
        ElMessage.error(body.message || '登录已过期,请重新登录')
        router.push('/login')
      } else {
        ElMessage.error(body.message || '请求失败')
      }
      return Promise.reject(body)
    }
    return body
  },
  error => {
    ElMessage.error('网络异常,请稍后重试')
    return Promise.reject(error)
  }
)

export default request
