<template>
  <el-container class="layout">
    <el-aside width="236px" class="aside">
      <div class="logo" role="button" tabindex="0" aria-label="双向组队平台 Campus TeamUp，返回工作台"
        @click="$router.push('/dashboard')"
        @keyup.enter="$router.push('/dashboard')"
        @keyup.space.prevent="$router.push('/dashboard')">
        <span class="logo-mark">
          <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="#fff" stroke-width="2" stroke-linecap="round">
            <circle cx="6" cy="7" r="2.4" /><circle cx="18" cy="7" r="2.4" /><circle cx="12" cy="17" r="2.4" />
            <path d="M7.8 8.8 10.8 15M16.2 8.8 13.2 15M8.5 7h7" />
          </svg>
        </span>
        <div class="logo-text"><b>双向组队平台</b><span>Campus TeamUp</span></div>
      </div>

      <nav class="nav">
        <template v-for="group in menuGroups" :key="group.label">
          <div class="nav-group" v-if="group.label">{{ group.label }}</div>
          <!-- 非路由入口:点开悬浮沟通窗(教师/管理员联系团队、群聊私聊都在这里) -->
          <button v-for="m in group.items.filter(i => i.action)" :key="m.label" type="button"
            class="nav-item nav-action" @click="onNavAction(m)">
            <el-icon :size="17"><component :is="m.icon" /></el-icon>
            <span>{{ m.label }}</span>
            <el-badge v-if="chatStore.unreadChats" :value="chatStore.unreadChats"
              :max="99" class="nav-badge" />
          </button>
          <router-link v-for="m in group.items.filter(i => !i.action)" :key="m.to" :to="m.to" class="nav-item"
            :class="{ active: isActive(m.to) }">
            <el-icon :size="17"><component :is="m.icon" /></el-icon>
            <span>{{ m.label }}</span>
            <el-badge v-if="m.to === '/notifications' && notify.unread" :value="notify.unread"
              :max="99" class="nav-badge" />
          </router-link>
        </template>
      </nav>

      <div class="side-user" role="button" tabindex="0"
        @click="$router.push('/profile')"
        @keyup.enter="$router.push('/profile')"
        @keyup.space.prevent="$router.push('/profile')">
        <el-avatar :size="34" class="side-avatar">{{ (auth.user?.realName || '?').slice(0, 1) }}</el-avatar>
        <div class="side-user-info"><b>{{ auth.user?.realName }}</b><span>{{ roleLabel }}</span></div>
      </div>
    </el-aside>

    <el-container class="body">
      <el-header class="header" height="60px">
        <div class="header-title">{{ $route.meta.title }}</div>
        <div class="header-right">
          <span class="live" :class="{ on: notify.connected }" :title="notify.connected ? '实时通知已连接' : '实时通知未连接'">
            <i />实时
          </span>

          <el-popover placement="bottom-end" :width="336" trigger="click" popper-class="notify-popper">
            <template #reference>
              <button class="icon-btn" :aria-label="notifyBadgeLabel">
                <el-badge :value="notify.unread" :hidden="!notify.unread" :max="99">
                  <el-icon :size="18"><Bell /></el-icon>
                </el-badge>
              </button>
            </template>
            <div class="notify-head">
              <b>通知</b>
              <div class="notify-ops">
                <el-button v-if="notifyList.length" link type="primary" size="small" @click="markAll">全部已读</el-button>
                <el-button link type="primary" size="small" @click="$router.push('/notifications')">更多</el-button>
              </div>
            </div>
            <div class="notify-list">
              <div v-if="!notifyList.length" class="notify-empty">暂无通知,有新动态会在这里提醒你</div>
              <div v-for="n in notifyList" :key="n.id" class="notify-item" :class="{ unread: !n.isRead }"
                @click="onRead(n)">
                <div class="notify-title">{{ n.title }}</div>
                <div class="notify-content">{{ n.content }}</div>
                <div class="notify-time">{{ (n.createTime || '').replace('T', ' ') }}</div>
              </div>
            </div>
          </el-popover>

          <el-divider direction="vertical" />

          <el-dropdown @command="onCommand">
            <span class="user-chip">
              <el-avatar :size="30" class="header-avatar">{{ (auth.user?.realName || '?').slice(0, 1) }}</el-avatar>
              <span class="user-name">{{ auth.user?.realName }}</span>
              <el-tag size="small" effect="plain">{{ roleLabel }}</el-tag>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                <el-dropdown-item command="achievements">成果中心</el-dropdown-item>
                <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="main">
        <router-view v-slot="{ Component }">
          <transition name="page" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </el-main>
    </el-container>
  </el-container>

  <!-- 悬浮沟通窗:候选人 ↔ 团队负责人 -->
  <ChatWidget />
  <!-- 音视频通话窗口:摄像头 / 麦克风 / 屏幕共享 -->
  <CallRoom />
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage, ElNotification } from 'element-plus'
import { useAuthStore } from '../store/auth'
import { useNotificationStore } from '../store/notification'
import { getNotifications, markNotificationRead, markAllNotificationsRead } from '../api'
import {
  HomeFilled, UserFilled, Opportunity, Tickets, Notebook, User,
  Trophy, Files, Bell, ChatLineSquare, Setting, List, MagicStick, Avatar,
} from '@element-plus/icons-vue'
import ChatWidget from '../components/ChatWidget.vue'
import CallRoom from '../components/CallRoom.vue'
import { useChatStore } from '../store/chat'
import { useCallStore } from '../store/call'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()
const notify = useNotificationStore()
const chatStore = useChatStore()
const notifyList = ref([])

/**
 * 通知铃铛的无障碍名称。
 *
 * <p>角标上的数字是按钮的可见文本,无障碍名称里需要包含它,
 * 否则屏幕阅读器读到的名称与可见文本不一致。
 */
const notifyBadgeLabel = computed(() =>
  notify.unread > 0 ? `通知中心,${notify.unread} 条未读` : '通知中心')

const menuGroups = computed(() => {
  const role = auth.user?.role
  const groups = [
    {
      label: '组队',
      items: [
        { to: '/dashboard', label: '工作台', icon: HomeFilled },
        { to: '/competitions', label: '竞赛中心', icon: Trophy },
        { to: '/teams', label: '团队广场', icon: UserFilled },
        { to: '/recruitments', label: '招募大厅', icon: Opportunity },
      ],
    },
    {
      label: '协作',
      items: [
        { to: '/my-applications', label: '申请与邀请', icon: Tickets },
        { to: '/projects', label: '项目管理', icon: Notebook },
        { to: '/my-teams', label: '我的团队', icon: Avatar },
        { to: '/my-tasks', label: '我的待办', icon: List },
        { to: '/achievements', label: '成果中心', icon: Files },
      ],
    },
    {
      label: '智能',
      items: [
        { to: '/ai-assistant', label: 'AI 助手', icon: MagicStick },
      ],
    },
    {
      label: '消息',
      items: [
        { to: '/notifications', label: '通知中心', icon: Bell },
        { to: '', label: '沟通', icon: ChatLineSquare, action: 'chat' },
      ],
    },
  ]
  if (role === 'TEACHER') {
    groups[3].items.push({ to: '/feedbacks', label: '教师工作台', icon: ChatLineSquare })
  }
  if (role === 'ADMIN') {
    // 管理员不参与组队,无申请与邀请页面
    groups[1].items = groups[1].items.filter(i => i.to !== '/my-applications')
    groups[3].items.push({ to: '/admin', label: '管理后台', icon: Setting })
  }
  if (role !== 'STUDENT' && role !== 'LEADER') {
    // 教师与管理员不参与组队,隐藏「我的团队」
    groups[1].items = groups[1].items.filter(i => i.to !== '/my-teams')
  }
  groups.push({
    label: '我的',
    items: [{ to: '/profile', label: '个人中心', icon: User }],
  })
  return groups
})

const roleLabel = computed(() => {
  const map = { STUDENT: '学生', LEADER: '负责人', TEACHER: '教师', ADMIN: '管理员' }
  return map[auth.user?.role] || '学生'
})

const isActive = to => route.path === to || route.path.startsWith(to + '/')

const loadList = async () => {
  try {
    const { data } = await getNotifications({ pageNum: 1, pageSize: 20 })
    notifyList.value = data.list || []
  } catch { /* 忽略 */ }
}

const onRead = async n => {
  if (!n.isRead) {
    try {
      await markNotificationRead(n.id)
      n.isRead = true
      notify.setUnread(Math.max(0, notify.unread - 1))
    } catch { /* 忽略 */ }
  }
}

const markAll = async () => {
  try {
    await markAllNotificationsRead()
    notifyList.value.forEach(n => { n.isRead = true })
    notify.setUnread(0)
    ElMessage.success('已全部标记为已读')
  } catch { /* 拦截器已提示 */ }
}

/** 侧边栏的「沟通」入口:展开悬浮沟通窗 */
const onNavAction = m => {
  if (m.action === 'chat') {
    chatStore.panelOpen = true
    chatStore.loadChats()
  }
}

const onCommand = cmd => {
  if (cmd === 'profile') router.push('/profile')
  if (cmd === 'achievements') router.push('/achievements')
  if (cmd === 'logout') {
    notify.disconnect()
    auth.logout()
    router.push('/login')
  }
}

/** 聊天消息已由沟通窗单独提示,这里只入列表,不再弹第二次 */
const CHAT_NOTICE_TITLE = '收到一条新消息'

/** 实时通知到达:更新列表 + 轻提示 */
const onRealtime = payload => {
  notifyList.value.unshift({ ...payload, isRead: false })
  if (notifyList.value.length > 20) notifyList.value.pop()
  if (payload.title === CHAT_NOTICE_TITLE) return
  ElNotification({
    title: payload.title,
    message: payload.content,
    type: 'info',
    position: 'bottom-right',
    duration: 4500,
  })
}

onMounted(() => {
  notify.refreshUnread()
  loadList()
  notify.connect(onRealtime)
  // 通话信令复用聊天通道,需与聊天 store 一起初始化
  chatStore.setSelfName(auth.user?.realName)
  useCallStore().bind()
})

onBeforeUnmount(() => notify.disconnect())
</script>

<style scoped>
.layout { height: 100vh; }
.aside {
  background:
    radial-gradient(circle at 12% 4%, rgba(135, 159, 141, 0.22), transparent 15rem),
    radial-gradient(circle at 110% 58%, rgba(181, 154, 97, 0.13), transparent 18rem),
    linear-gradient(180deg, var(--brand-900), #1c2d25);
  display: flex; flex-direction: column;
}

.logo {
  height: 64px; display: flex; align-items: center; gap: 10px; padding: 0 16px; cursor: pointer;
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);
}
.logo-mark {
  width: 34px; height: 34px; border-radius: 10px; flex-shrink: 0;
  background: linear-gradient(135deg, var(--brand-400), var(--brand-600) 62%, var(--accent));
  display: flex; align-items: center; justify-content: center;
  box-shadow: 0 5px 16px rgba(0, 0, 0, 0.25), inset 0 1px 0 rgba(255, 255, 255, 0.25);
  transition: transform var(--motion-base) var(--ease-spring), box-shadow var(--motion-base) ease;
}
.logo:hover .logo-mark { transform: rotate(-5deg) scale(1.06); box-shadow: 0 8px 18px rgba(0, 0, 0, 0.3); }
.logo-text { display: flex; flex-direction: column; line-height: 1.25; }
.logo-text b { color: #fff; font-size: 15px; letter-spacing: 0.5px; }
.logo-text span { color: rgba(255, 255, 255, 0.68); font-size: 11px; }

.nav { flex: 1; padding: 10px 12px; display: flex; flex-direction: column; gap: 3px; overflow-y: auto; }
.nav-group {
  padding: 14px 14px 6px; font-size: 11px; letter-spacing: 1.2px;
  color: rgba(255, 255, 255, 0.68); font-weight: 600;
}
.nav-item {
  position: relative;
  display: flex; align-items: center; gap: 10px; height: 40px; padding: 0 14px;
  border-radius: 9px; color: rgba(255, 255, 255, 0.66); text-decoration: none;
  font-size: 14px;
  transition: background var(--motion-fast) ease, color var(--motion-fast) ease,
    transform var(--motion-fast) var(--ease-out), box-shadow var(--motion-fast) ease;
}
.nav-item :deep(.el-icon) { transition: transform var(--motion-base) var(--ease-spring), color var(--motion-fast) ease; }
.nav-item:hover { background: rgba(255, 255, 255, 0.085); color: #fff; transform: translateX(3px); }
/* 「沟通」不是路由,用 button 渲染,需去掉按钮默认样式 */
.nav-action {
  width: 100%; border: none; background: transparent; cursor: pointer;
  font-family: inherit; text-align: left;
}
.nav-action:focus-visible { outline: 2px solid var(--accent); outline-offset: 2px; }
.nav-item:hover :deep(.el-icon) { transform: rotate(-5deg) scale(1.12); color: #fff; }
.nav-item.active {
  background: linear-gradient(100deg, var(--brand-600), var(--brand-500) 68%, var(--brand-400));
  color: #fff; font-weight: 600;
  box-shadow: 0 5px 16px rgba(80, 111, 91, 0.36), inset 0 1px 0 rgba(255, 255, 255, 0.16);
}
.nav-item.active::after {
  content: ''; position: absolute; right: 9px; width: 5px; height: 5px; border-radius: 50%;
  background: var(--accent); box-shadow: 0 0 0 4px rgba(181, 154, 97, 0.16);
}
.nav-badge { margin-left: auto; }
.nav-badge :deep(.el-badge__content) { border: none; }

.side-user {
  margin: 12px; padding: 10px 12px; border-radius: 10px; background: rgba(255, 255, 255, 0.06);
  display: flex; gap: 10px; align-items: center; cursor: pointer;
  transition: background var(--motion-fast) ease, transform var(--motion-fast) var(--ease-out),
    box-shadow var(--motion-fast) ease;
}
.side-user:hover { background: rgba(255, 255, 255, 0.115); transform: translateY(-1px); box-shadow: 0 7px 18px rgba(0, 0, 0, 0.13); }
.side-avatar { background: linear-gradient(135deg, var(--brand-500), var(--accent)); color: #fff; font-weight: 600; }
.side-user-info { display: flex; flex-direction: column; line-height: 1.3; }
.side-user-info b { color: #fff; font-size: 13px; }
.side-user-info span { color: rgba(255, 255, 255, 0.72); font-size: 11px; }

.body { min-width: 0; }
.header {
  background: rgba(255, 254, 250, 0.91); backdrop-filter: blur(12px);
  display: flex; align-items: center; justify-content: space-between;
  border-bottom: 1px solid var(--line);
}
.header-title { font-size: 17px; font-weight: 600; color: var(--ink); }
.header-right { display: flex; align-items: center; gap: 10px; }
.live {
  display: inline-flex; align-items: center; gap: 5px; font-size: 11.5px; color: var(--ink-3);
  padding: 3px 9px; border-radius: 999px; border: 1px solid var(--line);
}
.live i { width: 6px; height: 6px; border-radius: 50%; background: #cfd8d5; }
.live.on { color: #21723d; border-color: #cfe9d8; background: #f2fbf5; }
.live.on i { background: var(--success); box-shadow: 0 0 0 3px rgba(79, 121, 93, 0.18); animation: livePulse 2.4s ease-out infinite; }
@keyframes livePulse { 50% { box-shadow: 0 0 0 6px rgba(79, 121, 93, 0.05); } }
.icon-btn {
  border: none; background: transparent; cursor: pointer; width: 36px; height: 36px;
  border-radius: 50%; display: flex; align-items: center; justify-content: center;
  color: var(--ink-2); transition: background var(--motion-fast) ease, color var(--motion-fast) ease,
    transform var(--motion-fast) var(--ease-spring);
}
.icon-btn:hover { background: var(--brand-50); color: var(--brand-700); transform: rotate(-6deg) scale(1.06); }
.icon-btn:active { transform: rotate(0) scale(0.94); }
.user-chip { display: flex; align-items: center; gap: 8px; cursor: pointer; outline: none; }
.header-avatar { background: linear-gradient(135deg, var(--brand-500), var(--accent)); color: #fff; font-weight: 600; }
.user-name { font-size: 14px; color: var(--ink); }
.main {
  padding: 20px; overflow-y: auto;
  background:
    radial-gradient(circle at 95% 2%, rgba(181, 154, 97, 0.09), transparent 22rem),
    radial-gradient(circle at 8% 92%, rgba(120, 133, 141, 0.06), transparent 24rem),
    var(--paper);
}

/* 通知面板 */
.notify-head { display: flex; justify-content: space-between; align-items: center; padding-bottom: 8px; border-bottom: 1px solid var(--line); }
.notify-ops { display: flex; gap: 12px; }
.notify-list { max-height: 380px; overflow-y: auto; margin: 0 -12px; }
.notify-empty { text-align: center; color: var(--ink-2); font-size: 13px; padding: 32px 0; }
.notify-item {
  padding: 10px 16px; border-bottom: 1px solid #f0f4f2; cursor: pointer;
  transition: background var(--motion-fast) ease, transform var(--motion-fast) var(--ease-out);
}
.notify-item:hover { background: linear-gradient(90deg, var(--brand-50), var(--accent-soft)); transform: translateX(3px); }
.notify-item.unread .notify-title::before {
  content: ''; display: inline-block; width: 6px; height: 6px; border-radius: 50%;
  background: var(--accent); margin-right: 6px; vertical-align: 2px;
}
.notify-title { font-size: 13px; font-weight: 600; color: var(--ink); }
.notify-content { font-size: 12px; color: var(--ink-2); margin: 3px 0; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.notify-time { font-size: 11px; color: #a3b1ac; }
</style>
