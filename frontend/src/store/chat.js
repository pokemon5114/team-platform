import { defineStore } from 'pinia'
import { ref } from 'vue'
import {
  getRecruitmentChats,
  getRecruitmentChatMessages,
  sendRecruitmentChatMessage,
  getDirectChats,
  openDirectChat as openDirectChatApi,
  getDirectChatMessages,
  sendDirectChatMessage,
  getRecruitmentChatInteractions,
  getDirectChatInteractions,
  startRecruitmentInteraction,
  startDirectInteraction,
  respondRecruitmentInteraction,
  respondDirectInteraction,
  cancelRecruitmentInteraction,
  cancelDirectInteraction,
} from '../api'

let socket = null
let retry = 0

/**
 * 沟通 store:同时承载两类会话。
 *
 * <ul>
 *   <li>RECRUITMENT:学生 ↔ 团队负责人,围绕某个招募岗位</li>
 *   <li>DIRECT:任意两人之间的一对一私聊,教师/管理员联系团队,
 *       以及项目群聊里点击成员姓名发起的私聊</li>
 * </ul>
 *
 * 两类会话共享同一个实时通道(/ws/chat),用事件名区分;
 * 互动请求(视频面试 / 通话)也走这条通道。
 */
export const useChatStore = defineStore('recruitmentChat', () => {
  /** 招募岗位会话 */
  const chats = ref([])
  const activeChatId = ref(null)
  const messages = ref([])
  const connected = ref(false)
  const loading = ref(false)
  /** 未读会话数(用于悬浮窗红点) */
  const unreadChats = ref(0)
  /** 悬浮窗展开状态:由页面按钮也能唤起,而不只是悬浮球 */
  const panelOpen = ref(false)

  /** 私聊会话 */
  const directChats = ref([])
  /** 当前会话类型:RECRUITMENT / DIRECT */
  const activeKind = ref('RECRUITMENT')
  /** 当前会话的互动记录(视频面试、预约面试等) */
  const interactions = ref([])
  /** 新消息到达的回调,由悬浮窗注册,用于弹出提示 */
  let incomingListener = null
  /** 通话信令回调,由通话 store 注册 */
  let callSignalListener = null
  /** 互动应答回调:对方接受后据此自动接通 */
  let callRespondedListener = null
  /** 当前登录用户姓名,信令里带上以便对端显示来电人 */
  const selfName = ref('')

  const registerIncoming = fn => {
    incomingListener = fn
  }

  const registerCallSignal = fn => {
    callSignalListener = fn
  }

  const registerCallResponded = fn => {
    callRespondedListener = fn
  }

  const setSelfName = name => {
    selfName.value = name || ''
  }

  /** 发送上行帧(通话信令走这里,复用同一条聊天通道) */
  const sendFrame = frame => {
    if (!socket || socket.readyState !== WebSocket.OPEN) return false
    try {
      socket.send(JSON.stringify(frame))
      return true
    } catch {
      return false
    }
  }

  const refreshUnread = () => {
    const all = [...chats.value, ...directChats.value]
    unreadChats.value = all.filter(c => (c.unreadCount || 0) > 0).length
  }

  async function loadChats() {
    try {
      const { data } = await getRecruitmentChats()
      chats.value = data || []
    } catch {
      chats.value = []
    }
    try {
      const { data } = await getDirectChats()
      directChats.value = data || []
    } catch {
      directChats.value = []
    }
    refreshUnread()
  }

  /** 展开悬浮窗并定位到某个招募会话 */
  async function showChat(chatId) {
    panelOpen.value = true
    await openChat(chatId)
  }

  async function openChat(chatId) {
    activeKind.value = 'RECRUITMENT'
    activeChatId.value = chatId
    loading.value = true
    try {
      const { data } = await getRecruitmentChatMessages(chatId)
      messages.value = data || []
      const chat = chats.value.find(c => c.chatId === chatId)
      if (chat) {
        chat.unreadCount = 0
        refreshUnread()
      }
    } catch {
      messages.value = []
    } finally {
      loading.value = false
    }
    loadInteractions()
  }

  /** 展开悬浮窗并定位到某个私聊 */
  async function showDirectChat(chatId) {
    panelOpen.value = true
    await openDirectChat(chatId)
  }

  async function openDirectChat(chatId) {
    activeKind.value = 'DIRECT'
    activeChatId.value = chatId
    loading.value = true
    try {
      const { data } = await getDirectChatMessages(chatId)
      messages.value = data || []
      const chat = directChats.value.find(c => c.chatId === chatId)
      if (chat) {
        chat.unreadCount = 0
        refreshUnread()
      }
    } catch {
      messages.value = []
    } finally {
      loading.value = false
    }
    loadInteractions()
  }

  /**
   * 与某个用户建立(或复用)私聊并打开。
   *
   * <p>群聊里点击成员姓名、教师工作台点击负责人,都走这里。
   */
  async function openWithPeer(peerId, scope = 'OTHER') {
    const { data } = await openDirectChatApi(peerId, scope)
    await loadChats()
    await showDirectChat(data)
    return data
  }

  function closeChat() {
    activeChatId.value = null
    messages.value = []
    interactions.value = []
  }

  function closePanel() {
    panelOpen.value = false
  }

  async function send(chatId, content) {
    return sendTo(activeKind.value, chatId, content)
  }

  async function sendTo(kind, chatId, content) {
    const trimmed = (content || '').trim()
    if (!trimmed) return null
    const isDirect = kind === 'DIRECT'
    const { data } = isDirect
      ? await sendDirectChatMessage(chatId, trimmed)
      : await sendRecruitmentChatMessage(chatId, trimmed)
    // 自己的消息通过接口返回,避免与实时推送重复
    if (activeChatId.value === chatId && !messages.value.some(m => m.id === data.id)) {
      messages.value.push(data)
    }
    const list = isDirect ? directChats : chats
    const chat = list.value.find(c => c.chatId === chatId)
    if (chat) {
      chat.lastMessage = trimmed
    }
    return data
  }

  /** 当前会话的互动记录 */
  async function loadInteractions() {
    const chatId = activeChatId.value
    if (chatId == null) {
      interactions.value = []
      return
    }
    try {
      const api = activeKind.value === 'DIRECT' ? getDirectChatInteractions : getRecruitmentChatInteractions
      const { data } = await api(chatId)
      interactions.value = data || []
    } catch {
      interactions.value = []
    }
  }

  /** 在当前会话发起互动请求 */
  async function startInteraction(type, extra = {}) {
    const chatId = activeChatId.value
    if (chatId == null) return null
    const api = activeKind.value === 'DIRECT' ? startDirectInteraction : startRecruitmentInteraction
    const { data } = await api(chatId, { type, ...extra })
    interactions.value.unshift(data)
    return data
  }

  /** 响应互动请求(接受 / 拒绝) */
  async function respondInteraction(interactionId, accept) {
    const api = activeKind.value === 'DIRECT' ? respondDirectInteraction : respondRecruitmentInteraction
    const { data } = await api(interactionId, accept)
    replaceInteraction(data)
    return data
  }

  /** 取消我发起的互动请求 */
  async function cancelInteraction(interactionId) {
    const api = activeKind.value === 'DIRECT' ? cancelDirectInteraction : cancelRecruitmentInteraction
    const { data } = await api(interactionId)
    replaceInteraction(data)
    return data
  }

  function replaceInteraction(view) {
    const index = interactions.value.findIndex(i => i.id === view.id)
    if (index >= 0) {
      interactions.value.splice(index, 1, view)
    }
  }

  /** 建立聊天实时通道 */
  function connect() {
    const token = localStorage.getItem('token')
    if (!token || socket) return

    const proto = window.location.protocol === 'https:' ? 'wss' : 'ws'
    socket = new WebSocket(`${proto}://${window.location.host}/ws/chat?token=${encodeURIComponent(token)}`)

    socket.onopen = () => {
      connected.value = true
      retry = 0
    }
    socket.onmessage = event => {
      try {
        const payload = JSON.parse(event.data)
        if (payload.event === 'CALL_SIGNAL' || payload.event === 'CALL_SIGNAL_FAILED') {
          if (callSignalListener) callSignalListener(payload.data, payload.event)
          return
        }
        if (payload.event === 'CHAT_INTERACTION_RESPONDED') {
          // 对方接受后立即接通,而不是只改一条状态
          if (callRespondedListener) callRespondedListener(payload.data)
          if (incomingListener) incomingListener({ kind: 'INTERACTION_RESPONDED', data: payload.data })
          return
        }
        if (payload.event === 'CHAT_INTERACTION') {
          if (incomingListener) incomingListener({ kind: 'INTERACTION', data: payload.data })
          return
        }
        const isDirect = payload.event === 'DIRECT_CHAT_MESSAGE'
        if (payload.event !== 'CHAT_MESSAGE' && !isDirect) return
        const msg = payload.data
        const kind = isDirect ? 'DIRECT' : 'RECRUITMENT'
        const list = isDirect ? directChats : chats
        const isActive = activeChatId.value === msg.chatId && activeKind.value === kind
        if (isActive) {
          if (!messages.value.some(m => m.id === msg.id)) {
            messages.value.push(msg)
          }
        } else {
          const chat = list.value.find(c => c.chatId === msg.chatId)
          if (chat) {
            chat.unreadCount = (chat.unreadCount || 0) + 1
            chat.lastMessage = msg.content
          } else {
            // 对端新建的会话本端还没有,拉一次列表
            loadChats()
          }
          refreshUnread()
        }
        if (incomingListener) {
          incomingListener({ kind, data: msg, active: isActive })
        }
      } catch { /* 忽略非法帧 */ }
    }
    socket.onclose = () => {
      connected.value = false
      socket = null
      if (retry < 5 && localStorage.getItem('token')) {
        retry += 1
        setTimeout(() => connect(), 1000 * 2 ** retry)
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

  return {
    chats, directChats, activeChatId, activeKind, messages, interactions, connected, loading,
    unreadChats, panelOpen,
    loadChats, openChat, openDirectChat, showChat, showDirectChat, openWithPeer,
    closeChat, showChatPanel: () => { panelOpen.value = true },
    closePanel, send, sendTo, loadInteractions, startInteraction, respondInteraction,
    cancelInteraction, registerIncoming, connect, disconnect,
    selfName, setSelfName, sendFrame, registerCallSignal, registerCallResponded,
  }
})
