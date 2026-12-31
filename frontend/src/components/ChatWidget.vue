<template>
  <!-- 悬浮沟通窗:岗位会话 + 私聊 + 联系人 -->
  <div class="chat-widget" :class="{ 'panel-open': panelOpen }">
    <!-- 收起态:右下角悬浮球 -->
    <button class="chat-fab" :class="{ 'has-unread': unreadChats > 0 }"
      :aria-label="unreadChats > 0 ? `沟通消息,${unreadChats} 个会话有新消息` : '沟通消息'"
      @click="togglePanel">
      <el-icon :size="20"><ChatLineSquare /></el-icon>
      <span v-if="unreadChats" class="fab-badge">{{ unreadChats > 99 ? '99+' : unreadChats }}</span>
    </button>

    <!-- 展开态:会话列表 + 消息区 -->
    <section v-show="panelOpen" class="chat-panel" :class="{ 'is-floating': !!panelRect }"
      :style="panelStyle" role="dialog" aria-label="沟通">
      <header class="panel-head panel-drag" @pointerdown="onDragStart">
        <div class="panel-title">
          <b>沟通</b>
          <span class="panel-status" :class="{ on: connected }">
            <i />{{ connected ? '实时已连接' : '离线' }}
          </span>
        </div>
        <button class="panel-close" aria-label="关闭沟通窗口" @click="chat.closePanel()">
          <el-icon :size="15"><Close /></el-icon>
        </button>
      </header>

      <nav class="panel-tabs" role="tablist">
        <button v-for="t in tabs" :key="t.key" role="tab" class="panel-tab"
          :class="{ active: tab === t.key }" :aria-selected="tab === t.key" @click="switchTab(t.key)">
          {{ t.label }}
          <span v-if="t.key === 'recruitment' && recruitmentUnread" class="tab-dot" />
          <span v-if="t.key === 'direct' && directUnread" class="tab-dot" />
        </button>
      </nav>

      <div class="panel-resizer" title="拖动调整窗口大小" @pointerdown="onResizeStart" />

      <div class="panel-body">
        <!-- 左侧列表 -->
        <aside class="chat-list">
          <!-- 联系人 -->
          <template v-if="tab === 'contacts'">
            <div class="contact-search">
              <el-input v-model="contactKeyword" size="small" placeholder="搜索姓名或团队"
                clearable @input="onSearchContacts" @keydown.enter="loadContacts" />
            </div>
            <div v-if="contactLoading" class="chat-empty">正在加载联系人…</div>
            <div v-else-if="!contacts.length" class="chat-empty">
              暂无可沟通的成员。管理员可联系平台内所有账号,教师可联系所有团队负责人及成员;学生与负责人只能联系本团队成员。
            </div>
            <button v-for="c in contacts" :key="`${c.userId}-${c.teamId}`" class="contact-item"
              @click="startWithContact(c)">
              <el-avatar :size="28" class="chat-avatar">{{ (c.realName || '?').slice(0, 1) }}</el-avatar>
              <div class="contact-main">
                <b>{{ c.realName }}</b>
                <span class="contact-title">{{ c.title }}</span>
              </div>
              <span class="contact-action">私聊</span>
            </button>
          </template>

          <!-- 会话 -->
          <template v-else>
            <div v-if="!currentList.length" class="chat-empty">
              <template v-if="tab === 'recruitment'">
                还没有岗位沟通。在招募大厅点「沟通」即可与团队负责人交流。
              </template>
              <template v-else>
                还没有私聊。切换到「联系人」找到老师或团队成员发起私聊,
                或在项目群聊里点击成员姓名。
              </template>
            </div>
            <button v-for="c in currentList" :key="c.chatId" class="chat-item"
              :class="{ active: c.chatId === activeChatId }" @click="selectChat(c)">
              <el-avatar :size="30" class="chat-avatar">{{ (c.peerName || '?').slice(0, 1) }}</el-avatar>
              <div class="chat-item-main">
                <div class="chat-item-top">
                  <b>{{ c.peerName }}</b>
                  <span class="chat-item-time">{{ shortTime(c.lastTime) }}</span>
                </div>
                <div class="chat-item-sub">
                  <span class="chat-item-pos">{{ subtitleOf(c) }}</span>
                </div>
                <div class="chat-item-last">{{ c.lastMessage || '开始沟通' }}</div>
              </div>
              <span v-if="c.unreadCount" class="chat-unread">{{ c.unreadCount }}</span>
            </button>
          </template>
        </aside>

        <!-- 消息区 -->
        <section class="chat-detail">
          <div v-if="!activeChatId" class="chat-empty detail-empty">
            选择左侧会话开始沟通,或从联系人 / 招募大厅 / 项目群聊发起对话。
          </div>
          <template v-else>
            <header class="detail-head">
              <div class="detail-who">
                <!-- 点击对方姓名可再次确认身份,私聊会话中已是一对一 -->
                <b class="peer-name" :title="activePeer?.peerTitle || ''">{{ activePeer?.peerName }}</b>
                <span class="detail-pos">{{ activePeer ? subtitleOf(activePeer) : '' }}</span>
              </div>
              <div class="detail-actions">
                <el-tooltip content="AI 会话摘要与快捷回复" placement="top">
                  <el-button size="small" text :loading="insightLoading" @click="loadInsight">
                    <el-icon><MagicStick /></el-icon>智能摘要
                  </el-button>
                </el-tooltip>
                <el-tooltip v-if="activeKind === 'RECRUITMENT' && activePeer?.peerId" content="转为私聊" placement="top">
                  <el-button size="small" text @click="toDirect">
                    <el-icon><Promotion /></el-icon>私聊
                  </el-button>
                </el-tooltip>
              </div>
            </header>

            <!-- 互动入口:视频、语音与预约面试仅负责人和指导教师可发起 -->
            <div class="interact-bar">
              <template v-if="canInitiate">
                <button v-for="a in actions" :key="a.type" class="interact-btn" :class="a.tone"
                  :title="a.hint" @click="onInteract(a)">
                  <el-icon :size="14"><component :is="a.icon" /></el-icon>
                  <span>{{ a.label }}</span>
                </button>
              </template>
              <span v-else class="interact-hint">
                <el-icon :size="13"><InfoFilled /></el-icon>
                {{ initiateHint || '视频、语音与预约面试由团队负责人或指导教师发起,你可以先用文字沟通' }}
              </span>
            </div>

            <!-- 互动记录:待处理请求 + 已确认待开始的预约面试 -->
            <div v-if="visibleInteractions.length" class="interact-stack">
              <div v-for="i in visibleInteractions" :key="i.id" class="interact-card" :class="i.status.toLowerCase()">
                <div class="interact-main">
                  <b>{{ i.typeLabel }}</b>
                  <span class="interact-status">{{ statusLabel(i.status) }}</span>
                  <div class="interact-desc">
                    {{ i.initiatorId === currentUserId ? '我发起' : i.initiatorName + ' 发起' }}
                    <template v-if="i.scheduleAt"> · 约定 {{ formatDateTime(i.scheduleAt) }}</template>
                    <template v-if="i.title && i.title !== i.typeLabel"> · {{ i.title }}</template>
                  </div>
                </div>
                <div class="interact-ops">
                  <template v-if="i.peerId === currentUserId && i.status === 'PENDING'">
                    <el-button size="small" type="primary" @click="onRespond(i, true)">接受</el-button>
                    <el-button size="small" plain @click="onRespond(i, false)">拒绝</el-button>
                  </template>
                  <el-button v-else-if="i.initiatorId === currentUserId && i.status === 'PENDING'"
                    size="small" text type="danger" @click="onCancel(i)">取消</el-button>
                  <el-tooltip v-else-if="i.type === 'INTERVIEW' && i.status === 'ACCEPTED'"
                    :disabled="canEnterInterview(i)" :content="interviewWaitHint(i)" placement="top">
                    <span>
                      <el-button size="small" type="primary" :disabled="!canEnterInterview(i)"
                        @click="enterInterview(i)">进入面试</el-button>
                    </span>
                  </el-tooltip>
                </div>
              </div>
            </div>

            <!-- 智能摘要:大模型优先,未配置时给出本地摘要 -->
            <div v-if="insight" class="insight-card">
              <div class="insight-head">
                <b>会话摘要</b>
                <span class="insight-mode">{{ insight.mode === 'LLM' ? '大模型生成' : '本地摘要' }}</span>
                <button class="insight-close" aria-label="关闭摘要" @click="insight = null">×</button>
              </div>
              <p class="insight-text">{{ insight.summary }}</p>
              <div v-if="insight.keywords?.length" class="insight-tags">
                <span v-for="k in insight.keywords" :key="k" class="insight-tag">{{ k }}</span>
              </div>
              <div v-if="insight.suggestions?.length" class="insight-suggests">
                <button v-for="(t, i) in insight.suggestions" :key="i" class="insight-suggest"
                  @click="useSuggestion(t)">{{ t }}</button>
              </div>
            </div>

            <div ref="listRef" class="msg-list">
              <div v-if="!messages.length" class="chat-empty detail-empty">还没有消息,打个招呼吧。</div>
              <div v-for="m in messages" :key="m.id" class="msg-row"
                :class="{ mine: m.senderId === currentUserId }">
                <el-avatar v-if="m.senderId !== currentUserId" :size="28" class="msg-avatar"
                  :title="`与 ${m.senderName} 私聊`" @click="privateWith(m)">
                  {{ (m.senderName || '?').slice(0, 1) }}
                </el-avatar>
                <div class="msg-body">
                  <span v-if="m.senderId !== currentUserId && activeKind === 'RECRUITMENT'"
                    class="msg-name" @click="privateWith(m)">{{ m.senderName }}</span>
                  <div class="msg-bubble" :class="{ mine: m.senderId === currentUserId }">{{ m.content }}</div>
                </div>
              </div>
            </div>

            <div class="msg-composer">
              <el-input v-model="draft" type="textarea" :rows="2" resize="none" maxlength="1000"
                placeholder="输入消息,Enter 发送,Shift+Enter 换行" @keydown.enter.exact.prevent="onSend" />
              <el-button type="primary" size="small" :loading="sending" @click="onSend">发送</el-button>
            </div>
          </template>
        </section>
      </div>
    </section>

    <!-- 预约面试时间 -->
    <el-dialog v-model="scheduleVisible" title="预约面试" width="360px" append-to-body>
      <div class="schedule-tip">选择希望面试的时间,对方确认后预约生效,面试将在约定时间开始。</div>
      <el-date-picker v-model="scheduleAt" type="datetime" placeholder="选择日期与时间"
        :disabled-date="d => d.getTime() < Date.now() - 86400000" style="width:100%" />
      <div class="schedule-extra">
        <el-input v-model="scheduleTitle" maxlength="120" placeholder="备注,如:第一次技术面" />
      </div>
      <template #footer>
        <el-button @click="scheduleVisible = false">取消</el-button>
        <el-button type="primary" :loading="interacting" @click="confirmSchedule">发送</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, watch, nextTick, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage, ElNotification } from 'element-plus'
import {
  ChatLineSquare, Close, VideoCamera, Phone, Monitor, Calendar, Promotion, MagicStick, InfoFilled,
} from '@element-plus/icons-vue'
import { useChatStore } from '../store/chat'
import { useAuthStore } from '../store/auth'
import { useCallStore } from '../store/call'
import { getDirectContacts, getChatInsight, getInteractionCapability } from '../api'

const chat = useChatStore()
const auth = useAuthStore()
const callStore = useCallStore()
const draft = ref('')
const sending = ref(false)
const listRef = ref()

const tab = ref('recruitment')
const contacts = ref([])
const contactKeyword = ref('')
const contactLoading = ref(false)

const scheduleVisible = ref(false)
const scheduleAt = ref(null)
const scheduleTitle = ref('')
const interacting = ref(false)
const openInteraction = ref(null)
const insight = ref(null)
const insightLoading = ref(false)
/** 当前会话能否发起音视频互动,由后端按会话参与方身份判定 */
const canInitiate = ref(true)
const initiateHint = ref('')

const actions = [
  { type: 'VIDEO', label: '视频面试', icon: VideoCamera, tone: 'gold', hint: '发起视频面试邀请' },
  { type: 'VOICE', label: '语音通话', icon: Phone, tone: 'brand', hint: '发起语音通话邀请' },
  { type: 'SCREEN', label: '共享屏幕', icon: Monitor, tone: 'brand', hint: '发起屏幕共享邀请' },
  { type: 'INTERVIEW', label: '预约面试', icon: Calendar, tone: 'plain', hint: '约定一个面试时间' },
]

const tabs = [
  { key: 'recruitment', label: '岗位沟通' },
  { key: 'direct', label: '私聊' },
  { key: 'contacts', label: '联系人' },
]

const panelOpen = computed(() => chat.panelOpen)
const connected = computed(() => chat.connected)

// ---------- 悬浮窗位置与大小 ----------
const PANEL_RECT_KEY = 'chat.panel.rect'
const PANEL_MIN_WIDTH = 440
const PANEL_MIN_HEIGHT = 320
/** 拖动或缩放过一次后,位置与大小按 fixed 坐标保存,刷新后恢复 */
const panelRect = ref(loadPanelRect())

function loadPanelRect () {
  try {
    const raw = localStorage.getItem(PANEL_RECT_KEY)
    if (!raw) return null
    const r = JSON.parse(raw)
    if (!r || !Number.isFinite(r.width) || !Number.isFinite(r.height)) return null
    return clampPanelRect(r)
  } catch {
    return null
  }
}

/** 限制在视口内,避免窗口变小后面板被拖到看不见的地方 */
function clampPanelRect (r) {
  const maxWidth = Math.max(PANEL_MIN_WIDTH, window.innerWidth - 26)
  const maxHeight = Math.max(PANEL_MIN_HEIGHT, window.innerHeight - 26)
  const width = Math.min(Math.max(PANEL_MIN_WIDTH, r.width || 660), maxWidth)
  const height = Math.min(Math.max(PANEL_MIN_HEIGHT, r.height || 500), maxHeight)
  const left = Math.min(Math.max(8, r.left || 0), Math.max(8, window.innerWidth - width - 13))
  const top = Math.min(Math.max(8, r.top || 0), Math.max(8, window.innerHeight - height - 13))
  return { left, top, width, height }
}

const panelStyle = computed(() => {
  const r = panelRect.value
  if (!r) return {}
  return {
    position: 'fixed',
    left: `${r.left}px`,
    top: `${r.top}px`,
    right: 'auto',
    bottom: 'auto',
    width: `${r.width}px`,
    height: `${r.height}px`,
  }
})

let dragState = null

const onDragStart = e => {
  if (e.button !== undefined && e.button !== 0) return
  if (e.target.closest('.panel-close')) return
  const el = e.currentTarget.closest('.chat-panel')
  if (!el) return
  const rect = el.getBoundingClientRect()
  dragState = {
    mode: 'move',
    startX: e.clientX,
    startY: e.clientY,
    base: clampPanelRect({ left: rect.left, top: rect.top, width: rect.width, height: rect.height }),
  }
  e.preventDefault()
}

const onResizeStart = e => {
  if (e.button !== undefined && e.button !== 0) return
  const el = e.currentTarget.closest('.chat-panel')
  if (!el) return
  const rect = el.getBoundingClientRect()
  dragState = {
    mode: 'resize',
    startX: e.clientX,
    startY: e.clientY,
    base: { left: rect.left, top: rect.top, width: rect.width, height: rect.height },
  }
  e.preventDefault()
  e.stopPropagation()
}

const onDragMove = e => {
  if (!dragState) return
  const dx = e.clientX - dragState.startX
  const dy = e.clientY - dragState.startY
  const base = dragState.base
  if (dragState.mode === 'move') {
    panelRect.value = clampPanelRect({
      left: base.left + dx, top: base.top + dy, width: base.width, height: base.height,
    })
  } else {
    panelRect.value = clampPanelRect({
      left: base.left, top: base.top, width: base.width + dx, height: base.height + dy,
    })
  }
}

const onDragEnd = () => {
  if (!dragState) return
  dragState = null
  if (panelRect.value) {
    localStorage.setItem(PANEL_RECT_KEY, JSON.stringify(panelRect.value))
  }
}

/** 浏览器窗口尺寸变化后把面板拉回可见区域 */
const onViewportResize = () => {
  if (panelRect.value) panelRect.value = clampPanelRect(panelRect.value)
}

const activeChatId = computed(() => chat.activeChatId)
const activeKind = computed(() => chat.activeKind)
const messages = computed(() => chat.messages)
const interactions = computed(() => chat.interactions)
const unreadChats = computed(() => chat.unreadChats)
const currentUserId = computed(() => auth.user?.id)

const recruitmentUnread = computed(() => chat.chats.some(c => (c.unreadCount || 0) > 0))
const directUnread = computed(() => chat.directChats.some(c => (c.unreadCount || 0) > 0))

const currentList = computed(() => (tab.value === 'direct' ? chat.directChats : chat.chats))
const activePeer = computed(() => {
  const list = activeKind.value === 'DIRECT' ? chat.directChats : chat.chats
  return list.find(c => c.chatId === activeChatId.value) || null
})

// 从项目群聊 / 团队详情等处打开私聊时,悬浮窗需自动切到「私聊」分栏,否则用户看不到刚打开的会话
watch(activeKind, kind => {
  if (chat.panelOpen && kind === 'DIRECT' && tab.value === 'recruitment') {
    tab.value = 'direct'
  }
})

// 会话可能由多处打开(列表点击、招募大厅「沟通」、项目/团队页点人私聊),
// 统一在会话变化时询问一次发起权限,避免漏刷新
watch([activeChatId, activeKind], () => {
  loadCapability()
})

const pendingInteractions = computed(() => interactions.value.filter(i => i.status === 'PENDING'))
/** 已接受的预约面试要一直显示在会话里,到点后可以点「进入面试」 */
const acceptedInterviews = computed(() =>
  interactions.value.filter(i => i.type === 'INTERVIEW' && i.status === 'ACCEPTED'))
const visibleInteractions = computed(() => {
  const list = [...pendingInteractions.value]
  acceptedInterviews.value.forEach(i => {
    if (!list.some(p => p.id === i.id)) list.push(i)
  })
  if (openInteraction.value) {
    const extra = interactions.value.find(i => i.id === openInteraction.value)
    if (extra && !list.some(p => p.id === extra.id)) return [extra, ...list]
  }
  return list
})

/** 每 30 秒刷新一次,用来判断预约面试是否已到约定时间 */
const now = ref(Date.now())
let clockTimer = null
const startClock = () => {
  stopClock()
  clockTimer = setInterval(() => { now.value = Date.now() }, 30000)
}
const stopClock = () => {
  if (clockTimer) {
    clearInterval(clockTimer)
    clockTimer = null
  }
}

/** 约定时间前 5 分钟即可进入,避免双方卡着秒数操作 */
const ENTER_AHEAD_MS = 5 * 60 * 1000
const canEnterInterview = i => !!i.scheduleAt
  && now.value + ENTER_AHEAD_MS >= new Date(i.scheduleAt).getTime()
const interviewWaitHint = i => i.scheduleAt
  ? `面试将在 ${formatDateTime(i.scheduleAt)} 开始,到点后即可进入`
  : '预约面试尚未确定时间'

/** 到点后进入预约面试:与视频通话走同一套媒体采集与协商流程 */
const enterInterview = async i => {
  if (!canEnterInterview(i)) {
    ElMessage.warning(interviewWaitHint(i))
    return
  }
  const mine = i.initiatorId === currentUserId.value
  const ready = await callStore.joinInterview({
    chatId: i.chatId,
    chatKind: i.chatKind,
    peerId: mine ? i.peerId : i.initiatorId,
    peerName: mine ? i.peerName : i.initiatorName,
    interactionId: i.id,
  })
  if (ready === false) {
    ElMessage.warning(callStore.error || '无法启动摄像头')
  }
}

const togglePanel = () => {
  if (panelOpen.value) {
    chat.closePanel()
    return
  }
  chat.panelOpen = true
  chat.loadChats()
}

const switchTab = key => {
  tab.value = key
  if (key === 'contacts' && !contacts.value.length) {
    loadContacts()
  } else if (key !== 'contacts') {
    chat.loadChats()
  }
}

const selectChat = async c => {
  insight.value = null
  if (tab.value === 'direct') {
    await chat.openDirectChat(c.chatId)
  } else {
    await chat.openChat(c.chatId)
  }
  openInteraction.value = null
  scrollToBottom()
}

/** 询问后端:当前用户在该会话能否发起音视频互动;失败时按允许处理,由服务端兜底拒绝 */
const loadCapability = async () => {
  if (!activeChatId.value) {
    canInitiate.value = true
    initiateHint.value = ''
    return
  }
  try {
    const { data } = await getInteractionCapability(activeKind.value, activeChatId.value)
    canInitiate.value = data?.canInitiate !== false
    initiateHint.value = data?.hint || ''
  } catch {
    canInitiate.value = true
    initiateHint.value = ''
  }
}

const loadContacts = async () => {
  contactLoading.value = true
  try {
    const { data } = await getDirectContacts({ keyword: contactKeyword.value || undefined })
    contacts.value = data || []
  } catch {
    contacts.value = []
  } finally {
    contactLoading.value = false
  }
}

let searchTimer = null
const onSearchContacts = () => {
  clearTimeout(searchTimer)
  searchTimer = setTimeout(loadContacts, 260)
}

/** 从联系人发起私聊 */
const startWithContact = async c => {
  try {
    await chat.openWithPeer(c.userId, 'TEAM')
    tab.value = 'direct'
    openInteraction.value = null
  } catch { /* 拦截器已提示 */ }
}

/** 岗位会话里转成一対一私聊 */
const toDirect = async () => {
  const peer = activePeer.value
  if (!peer?.peerId) return
  try {
    await chat.openWithPeer(peer.peerId, 'RECRUITMENT')
    tab.value = 'direct'
  } catch { /* 拦截器已提示 */ }
}

/** 点消息发送人姓名 / 头像 → 私聊(仅招募会话中需要,私聊里本就是一对一) */
const privateWith = async m => {
  if (activeKind.value === 'DIRECT') return
  try {
    await chat.openWithPeer(m.senderId, 'RECRUITMENT')
    tab.value = 'direct'
  } catch { /* 拦截器已提示 */ }
}

const scrollToBottom = async () => {
  await nextTick()
  if (listRef.value) {
    listRef.value.scrollTop = listRef.value.scrollHeight
  }
}

const onSend = async () => {
  if (!activeChatId.value || !draft.value.trim() || sending.value) return
  sending.value = true
  try {
    await chat.send(activeChatId.value, draft.value)
    draft.value = ''
    scrollToBottom()
  } catch { /* 拦截器已提示 */ } finally {
    sending.value = false
  }
}

/** 发起互动:预约面试单独弹窗选时间;其余三种先真正打开摄像头 / 麦克风 / 屏幕 */
const onInteract = async a => {
  if (!activeChatId.value) return
  if (a.type === 'INTERVIEW') {
    scheduleAt.value = null
    scheduleTitle.value = ''
    scheduleVisible.value = true
    return
  }
  interacting.value = true
  try {
    let view = null
    try {
      view = await chat.startInteraction(a.type, { title: a.label })
    } catch {
      // 已有一条同类型的待处理请求时,直接复用它打开通话,而不是什么都不发生
      view = interactions.value.find(i => i.type === a.type && i.status === 'PENDING') || null
      if (!view) return
    }
    // 采集本地媒体并进入等待接通;对方接受后再建立连接
    const ready = await callStore.prepare({
      kind: a.type,
      chatId: activeChatId.value,
      chatKind: activeKind.value,
      peerId: view?.peerId || activePeer.value?.peerId,
      peerName: activePeer.value?.peerName,
      interactionId: view?.id,
    })
    if (ready !== false) {
      ElMessage.success(`${a.label}已发起,等待对方接听`)
    } else {
      ElMessage.warning(callStore.error || '无法启动媒体设备')
    }
  } catch { /* 拦截器已提示 */ } finally {
    interacting.value = false
  }
}

/** 生成当前会话的智能摘要 */
const loadInsight = async () => {
  if (!activeChatId.value || insightLoading.value) return
  insightLoading.value = true
  try {
    const { data } = await getChatInsight(activeKind.value, activeChatId.value)
    insight.value = data
  } catch { /* 拦截器已提示 */ } finally {
    insightLoading.value = false
  }
}

/** 点击建议直接填入输入框 */
const useSuggestion = text => {
  draft.value = text
}

const confirmSchedule = async () => {
  if (!scheduleAt.value) {
    ElMessage.warning('请选择面试时间')
    return
  }
  interacting.value = true
  try {
    await chat.startInteraction('INTERVIEW', {
      title: scheduleTitle.value || '预约面试',
      scheduleAt: toLocalDateTime(scheduleAt.value),
    })
    scheduleVisible.value = false
    ElMessage.success('预约已发送,等待对方确认')
  } catch { /* 拦截器已提示 */ } finally {
    interacting.value = false
  }
}

const onRespond = async (i, accept) => {
  try {
    await chat.respondInteraction(i.id, accept)
    if (!accept) {
      ElMessage.success('已拒绝')
      return
    }
    if (i.type === 'INTERVIEW') {
      // 预约面试只是确认了时间,不立即开始,到约定时间再从会话卡片进入
      ElMessage.success(i.scheduleAt
        ? `已接受预约,面试将于 ${formatDateTime(i.scheduleAt)} 开始`
        : '已接受预约')
      return
    }
    ElMessage.success('已接受')
    // 视频 / 语音 / 屏幕共享:接受后立刻打开摄像头 / 麦克风,并由接听方发起协商
    const ready = await callStore.prepare({
      kind: i.type,
      chatId: i.chatId,
      chatKind: i.chatKind,
      peerId: i.initiatorId,
      peerName: i.initiatorName,
      interactionId: i.id,
      isOfferer: true,
    })
    if (ready !== false) {
      await callStore.negotiate()
    } else {
      ElMessage.warning(callStore.error || '无法启动媒体设备')
    }
  } catch { /* 拦截器已提示 */ }
}

const onCancel = async i => {
  try {
    await chat.cancelInteraction(i.id)
    ElMessage.success('已取消')
  } catch { /* 拦截器已提示 */ }
}

/** 后端 LocalDateTime 需要 yyyy-MM-ddTHH:mm:ss,不能用 toISOString(会带时区) */
const toLocalDateTime = date => {
  const d = new Date(date)
  const pad = n => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}:00`
}

const formatDateTime = value => String(value).replace('T', ' ').slice(0, 16)

const statusLabel = status => ({
  PENDING: '待响应', ACCEPTED: '已接受', REJECTED: '已拒绝', CANCELLED: '已取消', EXPIRED: '已过期',
}[status] || status)

const subtitleOf = c => {
  if (activeKind.value === 'DIRECT' || c.peerTitle) {
    return c.peerTitle || '私聊'
  }
  return [c.positionName, c.teamName].filter(Boolean).join(' · ')
}

/** 会话时间简写:今天显示时分,更早显示日期 */
const shortTime = value => {
  if (!value) return ''
  const time = String(value).replace('T', ' ')
  const today = new Date().toISOString().slice(0, 10)
  return time.startsWith(today) ? time.slice(11, 16) : time.slice(5, 10)
}

/**
 * 收到新消息时的提示:不在该会话中才弹,避免自己正在看还被打扰。
 * 点击提示直接跳到那个会话。
 */
const onIncoming = ({ kind, data, active }) => {
  if (kind === 'INTERACTION') {
    // 正在看这个会话时实时把来电卡片补进列表,否则要切走再切回才看得到
    if (String(data.chatId) === String(activeChatId.value)
        && String(data.chatKind) === String(activeKind.value)) {
      chat.loadInteractions()
    }
  }
  if (kind === 'INTERACTION_RESPONDED') {
    // 通话界面由 CallRoom 接管,这里只同步会话内的互动记录
    if (String(data.chatId) === String(activeChatId.value)) {
      chat.loadInteractions()
    }
    return
  }
  if (kind === 'INTERACTION') {
    ElNotification({
      title: '收到互动请求',
      message: `${data.initiatorName} 发起了 ${data.typeLabel}${data.type === 'INTERVIEW' ? '(预约面试)' : ''}`,
      type: 'info',
      position: 'bottom-right',
      duration: 6000,
      onClick: () => {
        chat.panelOpen = true
        tab.value = data.chatKind === 'DIRECT' ? 'direct' : 'recruitment'
        if (data.chatKind === 'DIRECT') chat.openDirectChat(data.chatId)
        else chat.openChat(data.chatId)
      },
    })
    // 来电不擅自打开摄像头:等用户点「接受」再采集,由 onRespond 完成接通
    return
  }
  if (active || !panelOpen.value) {
    ElNotification({
      title: data.senderName || '新消息',
      message: data.content,
      type: 'success',
      position: 'bottom-right',
      duration: 5000,
      onClick: () => {
        chat.panelOpen = true
        tab.value = kind === 'DIRECT' ? 'direct' : 'recruitment'
        if (kind === 'DIRECT') chat.openDirectChat(data.chatId)
        else chat.openChat(data.chatId)
      },
    })
  }
}

onMounted(() => {
  chat.registerIncoming(onIncoming)
  chat.loadChats()
  chat.connect()
  startClock()
  window.addEventListener('pointermove', onDragMove)
  window.addEventListener('pointerup', onDragEnd)
  window.addEventListener('resize', onViewportResize)
})

onBeforeUnmount(() => {
  chat.registerIncoming(null)
  chat.disconnect()
  stopClock()
  window.removeEventListener('pointermove', onDragMove)
  window.removeEventListener('pointerup', onDragEnd)
  window.removeEventListener('resize', onViewportResize)
})
</script>

<style scoped>
.chat-widget {
  position: fixed; right: 22px; bottom: 22px; z-index: 2000;
  display: flex; flex-direction: column; align-items: flex-end; gap: 12px;
  font-size: 13px;
}

/* 悬浮球 */
.chat-fab {
  width: 46px; height: 46px; border-radius: 50%; border: none; cursor: pointer;
  background: linear-gradient(135deg, var(--brand-600), var(--brand-500) 62%, var(--accent));
  color: #fff; display: flex; align-items: center; justify-content: center;
  box-shadow: var(--shadow-2), inset 0 1px 0 rgba(255, 255, 255, 0.25);
  transition: transform var(--motion-base) var(--ease-spring), box-shadow var(--motion-base) ease;
}
.chat-fab:hover { transform: translateY(-3px) scale(1.05); }
.chat-fab:active { transform: scale(0.95); }
.fab-badge {
  position: absolute; top: -4px; right: -4px; min-width: 19px; height: 19px; padding: 0 5px;
  border-radius: 999px; background: var(--clay); color: #fff;
  font-size: 11px; font-weight: 700; line-height: 19px; text-align: center;
  box-shadow: 0 2px 8px rgba(155, 121, 107, 0.45);
}

/* 面板 */
.chat-panel {
  position: relative;
  width: 660px; max-width: calc(100vw - 44px); height: 500px; max-height: calc(100vh - 120px);
  background: var(--card); border: 1px solid var(--line); border-radius: var(--radius-lg);
  box-shadow: var(--shadow-3); display: flex; flex-direction: column; overflow: hidden;
  transform-origin: bottom right;
  animation: chatPop 220ms var(--ease-out);
}
/* 拖动或缩放后位置由内联样式接管,不再受默认最大尺寸限制 */
.chat-panel.is-floating { max-width: none; max-height: none; animation: none; }
.panel-drag { cursor: move; user-select: none; touch-action: none; }
.panel-resizer {
  position: absolute; right: 0; bottom: 0; width: 18px; height: 18px;
  cursor: nwse-resize; z-index: 5; touch-action: none;
}
.panel-resizer::before {
  content: ''; position: absolute; right: 4px; bottom: 4px; width: 9px; height: 9px;
  border-right: 2px solid var(--line); border-bottom: 2px solid var(--line);
  border-radius: 0 0 3px 0; opacity: 0.85;
}
.panel-resizer:hover::before { border-color: var(--brand-500); opacity: 1; }
@keyframes chatPop {
  from { opacity: 0; transform: translateY(12px) scale(0.97); }
  to { opacity: 1; transform: none; }
}

.panel-head {
  display: flex; align-items: center; justify-content: space-between;
  padding: 11px 14px;
  background: linear-gradient(100deg, var(--brand-900), var(--brand-700) 68%, var(--brand-500));
  color: #fff;
}
.panel-title { display: flex; align-items: center; gap: 10px; }
.panel-title b { font-size: 14px; letter-spacing: 0.5px; }
.panel-status {
  display: inline-flex; align-items: center; gap: 5px; font-size: 11px;
  color: rgba(255, 255, 255, 0.72);
}
.panel-status i { width: 6px; height: 6px; border-radius: 50%; background: rgba(255, 255, 255, 0.4); }
.panel-status.on { color: rgba(255, 255, 255, 0.92); }
.panel-status.on i { background: #7ddc9a; box-shadow: 0 0 0 3px rgba(125, 220, 154, 0.25); }
.panel-close {
  border: none; background: rgba(255, 255, 255, 0.12); color: #fff; cursor: pointer;
  width: 26px; height: 26px; border-radius: 8px; display: flex; align-items: center; justify-content: center;
  transition: background var(--motion-fast) ease;
}
.panel-close:hover { background: rgba(255, 255, 255, 0.24); }

/* 标签页 */
.panel-tabs { display: flex; gap: 2px; padding: 0 10px; border-bottom: 1px solid var(--line); background: var(--paper); }
.panel-tab {
  position: relative; border: none; background: transparent; cursor: pointer;
  padding: 9px 12px; font-size: 12.5px; color: var(--ink-2);
  border-bottom: 2px solid transparent; transition: color var(--motion-fast) ease;
}
.panel-tab:hover { color: var(--brand-700); }
.panel-tab.active { color: var(--brand-900); font-weight: 600; border-bottom-color: var(--accent); }
.tab-dot {
  display: inline-block; width: 6px; height: 6px; border-radius: 50%;
  background: var(--clay); margin-left: 3px; vertical-align: middle;
}

.panel-body { flex: 1; min-height: 0; display: flex; }

/* 会话列表 */
.chat-list {
  width: 244px; flex-shrink: 0; border-right: 1px solid var(--line);
  overflow-y: auto; background: var(--paper);
}
.chat-item {
  width: 100%; border: none; background: transparent; cursor: pointer; text-align: left;
  display: flex; gap: 9px; padding: 10px 12px; border-bottom: 1px solid var(--line-soft);
  transition: background var(--motion-fast) ease, transform var(--motion-fast) var(--ease-out);
}
.chat-item:hover { background: var(--brand-50); transform: translateX(2px); }
.chat-item.active { background: var(--card); box-shadow: inset 3px 0 0 var(--accent); }
.chat-avatar { background: linear-gradient(135deg, var(--brand-500), var(--accent)); color: #fff; font-weight: 600; flex-shrink: 0; }
.chat-item-main { flex: 1; min-width: 0; }
.chat-item-top { display: flex; align-items: baseline; justify-content: space-between; gap: 6px; }
.chat-item-top b { font-size: 13px; color: var(--ink); }
.chat-item-time { font-size: 11px; color: var(--ink-3); flex-shrink: 0; }
.chat-item-pos { font-size: 11px; color: var(--brand-600); }
.chat-item-last {
  font-size: 11.5px; color: var(--ink-3); margin-top: 2px;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
}
.chat-unread {
  min-width: 17px; height: 17px; padding: 0 5px; border-radius: 999px;
  background: var(--clay); color: #fff; font-size: 10.5px; font-weight: 700;
  line-height: 17px; text-align: center; flex-shrink: 0; align-self: center;
}
.chat-empty { padding: 20px 14px; color: var(--ink-3); font-size: 12px; line-height: 1.7; }

/* 联系人 */
.contact-search { padding: 9px 10px; border-bottom: 1px solid var(--line-soft); position: sticky; top: 0; background: var(--paper); z-index: 1; }
.contact-item {
  width: 100%; border: none; background: transparent; cursor: pointer; text-align: left;
  display: flex; align-items: center; gap: 9px; padding: 9px 12px;
  border-bottom: 1px solid var(--line-soft); transition: background var(--motion-fast) ease;
}
.contact-item:hover { background: var(--brand-50); }
.contact-main { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 1px; }
.contact-main b { font-size: 12.5px; color: var(--ink); }
.contact-title { font-size: 11px; color: var(--ink-3); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.contact-action {
  font-size: 11px; color: var(--accent-strong); border: 1px solid var(--accent);
  border-radius: 999px; padding: 1px 8px; flex-shrink: 0;
}

/* 消息区 */
.chat-detail { flex: 1; min-width: 0; display: flex; flex-direction: column; }
.detail-empty { display: flex; align-items: center; justify-content: center; height: 100%; text-align: center; }
.detail-head {
  padding: 8px 14px; border-bottom: 1px solid var(--line-soft);
  display: flex; align-items: center; justify-content: space-between; gap: 8px;
}
.detail-who { display: flex; align-items: baseline; gap: 8px; min-width: 0; }
.peer-name { font-size: 13.5px; color: var(--ink); }
.detail-pos { font-size: 11.5px; color: var(--ink-3); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.detail-actions :deep(.el-button) { font-size: 12px; }

/* 互动入口 */
.interact-bar {
  display: flex; gap: 6px; padding: 6px 12px; border-bottom: 1px solid var(--line-soft);
  background: var(--card); flex-wrap: nowrap; overflow-x: auto; scrollbar-width: none;
}
.interact-bar::-webkit-scrollbar { display: none; }
.interact-btn {
  display: inline-flex; align-items: center; gap: 4px; cursor: pointer;
  border: 1px solid var(--line); background: var(--card); color: var(--ink-2);
  border-radius: 999px; padding: 3px 10px; font-size: 11.5px;
  transition: all var(--motion-fast) var(--ease-out);
}
.interact-btn:hover { border-color: var(--brand-400); color: var(--brand-700); background: var(--brand-50); transform: translateY(-1px); }
.interact-btn.gold { border-color: var(--accent); color: var(--accent-strong); background: var(--accent-soft); }
.interact-btn.gold:hover { background: #ecdfc7; }
.interact-hint {
  display: inline-flex; align-items: center; gap: 5px;
  font-size: 11.5px; line-height: 1.6; color: var(--ink-3);
}

/* 互动卡片 */
.interact-stack {
  display: flex; flex-direction: column; gap: 6px; padding: 8px 12px 0;
  max-height: 148px; overflow-y: auto;
}
.interact-card {
  display: flex; align-items: center; justify-content: space-between; gap: 10px;
  border: 1px solid var(--line); border-left: 3px solid var(--accent);
  border-radius: var(--radius); padding: 7px 10px; background: var(--accent-soft);
}
.interact-card.accepted { border-left-color: var(--brand-500); background: var(--brand-50); }
.interact-card.rejected, .interact-card.cancelled, .interact-card.expired { border-left-color: var(--line); background: var(--paper); opacity: 0.8; }
.interact-main { min-width: 0; }
.interact-main b { font-size: 12.5px; color: var(--ink); }
.interact-status { font-size: 11px; color: var(--ink-3); margin-left: 6px; }
.interact-desc { font-size: 11px; color: var(--ink-3); margin-top: 1px; }
.interact-ops { display: flex; gap: 4px; flex-shrink: 0; }

.msg-list { flex: 1; min-height: 0; overflow-y: auto; padding: 12px 14px; background: var(--paper); }
.msg-row { display: flex; gap: 8px; align-items: flex-start; margin-bottom: 10px; }
.msg-row.mine { flex-direction: row-reverse; }
.msg-avatar { background: var(--brand-100); color: var(--brand-700); font-weight: 600; flex-shrink: 0; cursor: pointer; }
.msg-body { display: flex; flex-direction: column; gap: 2px; max-width: 76%; }
.msg-row.mine .msg-body { align-items: flex-end; }
.msg-name { font-size: 11px; color: var(--ink-3); cursor: pointer; }
.msg-name:hover { color: var(--brand-700); text-decoration: underline; }
.msg-bubble {
  padding: 8px 11px; border-radius: 10px;
  background: var(--card); border: 1px solid var(--line); color: var(--ink);
  line-height: 1.6; white-space: pre-wrap; overflow-wrap: anywhere;
  box-shadow: var(--shadow-1);
}
.msg-bubble.mine {
  background: linear-gradient(135deg, var(--brand-600), var(--brand-500));
  border-color: transparent; color: #fff;
}

.msg-composer {
  display: flex; gap: 8px; align-items: flex-end; padding: 10px 12px;
  border-top: 1px solid var(--line); background: var(--card);
}
.msg-composer :deep(.el-textarea) { flex: 1; }
.msg-composer :deep(.el-textarea__inner) { padding: 7px 10px; font-size: 13px; }

/* 智能摘要 */
.insight-card {
  margin: 8px 12px 0; padding: 9px 11px; border-radius: var(--radius);
  border: 1px solid var(--line); border-left: 3px solid var(--brand-400);
  background: var(--brand-50);
}
.insight-head { display: flex; align-items: center; gap: 8px; }
.insight-head b { font-size: 12.5px; color: var(--brand-900); }
.insight-mode { font-size: 10.5px; color: var(--accent-strong); background: var(--accent-soft); border-radius: 999px; padding: 1px 7px; }
.insight-close { margin-left: auto; border: none; background: transparent; cursor: pointer; color: var(--ink-3); font-size: 15px; line-height: 1; }
.insight-text { margin: 5px 0 0; font-size: 12px; color: var(--ink-2); line-height: 1.65; }
.insight-tags { display: flex; flex-wrap: wrap; gap: 4px; margin-top: 6px; }
.insight-tag { font-size: 10.5px; color: var(--brand-700); background: var(--card); border: 1px solid var(--line); border-radius: 999px; padding: 1px 7px; }
.insight-suggests { display: flex; flex-wrap: wrap; gap: 5px; margin-top: 7px; }
.insight-suggest {
  border: 1px dashed var(--brand-300); background: var(--card); color: var(--brand-700);
  border-radius: 8px; padding: 3px 8px; font-size: 11px; cursor: pointer;
  transition: all var(--motion-fast) var(--ease-out);
}
.insight-suggest:hover { background: var(--brand-100); border-style: solid; }

.schedule-tip { font-size: 12px; color: var(--ink-2); margin-bottom: 8px; }
.schedule-extra { margin-top: 8px; }

@media (max-width: 720px) {
  .chat-panel { width: calc(100vw - 32px); height: 62vh; }
  .chat-list { width: 152px; }
  .interact-btn span { display: none; }
}
</style>
