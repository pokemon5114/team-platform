import { defineStore } from 'pinia'
import { ref } from 'vue'
import { getUnreadCount } from '../api'

let socket = null
let retry = 0

export const useNotificationStore = defineStore('notification', () => {
  const unread = ref(0)
  const latest = ref(null)
  const connected = ref(false)

  async function refreshUnread() {
    try {
      const { data } = await getUnreadCount()
      unread.value = data || 0
    } catch { /* 忽略 */ }
  }

  function setUnread(value) {
    unread.value = value
  }

  /** 建立实时通知通道 */
  function connect(onMessage) {
    const token = localStorage.getItem('token')
    if (!token || socket) return

    const proto = window.location.protocol === 'https:' ? 'wss' : 'ws'
    socket = new WebSocket(`${proto}://${window.location.host}/ws/notification?token=${encodeURIComponent(token)}`)

    socket.onopen = () => {
      connected.value = true
      retry = 0
    }
    socket.onmessage = event => {
      try {
        const payload = JSON.parse(event.data)
        if (payload.event === 'NOTIFICATION') {
          latest.value = payload.data
          unread.value += 1
          onMessage?.(payload.data)
        }
      } catch { /* 忽略非法帧 */ }
    }
    socket.onclose = () => {
      connected.value = false
      socket = null
      // 断线重连:最多 5 次,指数退避
      if (retry < 5 && localStorage.getItem('token')) {
        retry += 1
        setTimeout(() => connect(onMessage), 1000 * 2 ** retry)
      }
    }
    socket.onerror = () => { /* 由 onclose 统一处理重连 */ }
  }

  function disconnect() {
    if (socket) {
      socket.onclose = null
      socket.close()
      socket = null
    }
    connected.value = false
    retry = 0
  }

  return { unread, latest, connected, refreshUnread, setUnread, connect, disconnect }
})
