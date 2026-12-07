<template>
  <div>
    <PageHeader title="通知中心" subtitle="所有动态都在这里汇总,新消息会实时出现" icon="Bell">
      <template #actions>
        <el-radio-group v-model="filter" size="default" @change="load">
          <el-radio-button value="all">全部</el-radio-button>
          <el-radio-button value="unread">未读</el-radio-button>
        </el-radio-group>
        <el-button plain :disabled="!notifyStore.unread" @click="markAll">全部已读</el-button>
      </template>
    </PageHeader>

    <el-card class="page-card">
      <div class="list" v-loading="loading">
        <article v-for="n in list" :key="n.id" class="note" :class="{ unread: !n.isRead }"
          role="button" tabindex="0" :aria-label="`${n.isRead ? '已读' : '未读'}通知：${n.title}`"
          @click="onRead(n)" @keyup.enter="onRead(n)" @keyup.space.prevent="onRead(n)">
          <span class="note-dot" />
          <div class="note-main">
            <div class="note-head">
              <span class="note-title">{{ n.title }}</span>
              <el-tag size="small" effect="plain" :type="typeOf(n.type)">{{ typeLabel(n.type) }}</el-tag>
            </div>
            <p class="note-content">{{ n.content }}</p>
            <div class="note-time">{{ fmt(n.createTime) }}</div>
          </div>
        </article>

        <EmptyState v-if="!loading && !list.length" title="暂无通知"
          description="申请、邀请、项目进展等动态都会推送到这里,也可以在页面上方订阅实时提醒。" icon="Bell" />
      </div>

      <div class="pagination-bar" v-if="total > pageSize">
        <el-pagination background layout="prev, pager, next" :total="total" :page-size="pageSize"
          :current-page="pageNum" @current-change="onPage" />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import PageHeader from '../components/PageHeader.vue'
import EmptyState from '../components/EmptyState.vue'
import { getNotifications, markNotificationRead, markAllNotificationsRead } from '../api'
import { useNotificationStore } from '../store/notification'

const notifyStore = useNotificationStore()
const list = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const loading = ref(false)
const filter = ref('all')

const fmt = v => (v ? String(v).replace('T', ' ').slice(0, 16) : '')
const typeLabel = t => ({
  SYSTEM: '系统', TEAM: '团队', APPLICATION: '申请', INVITATION: '邀请',
  PROJECT: '项目', FEEDBACK: '教师反馈', ACHIEVEMENT: '成果', AUDIT: '审核',
}[t] || '通知')
const typeOf = t => ({
  SYSTEM: 'info', TEAM: 'primary', APPLICATION: 'success', INVITATION: 'warning',
  PROJECT: 'primary', FEEDBACK: 'warning', ACHIEVEMENT: 'success', AUDIT: 'danger',
}[t] || 'info')

const load = async () => {
  loading.value = true
  try {
    const { data } = await getNotifications({
      pageNum: pageNum.value,
      pageSize,
      unreadOnly: filter.value === 'unread',
    })
    list.value = data.list || []
    total.value = data.total || 0
  } catch { /* 拦截器已提示 */ } finally {
    loading.value = false
  }
}

const onRead = async n => {
  if (n.isRead) return
  try {
    await markNotificationRead(n.id)
    n.isRead = true
    notifyStore.setUnread(Math.max(0, notifyStore.unread - 1))
  } catch { /* 拦截器已提示 */ }
}

const markAll = async () => {
  try {
    await markAllNotificationsRead()
    list.value.forEach(n => { n.isRead = true })
    notifyStore.setUnread(0)
    ElMessage.success('已全部标记为已读')
  } catch { /* 拦截器已提示 */ }
}

const onPage = p => {
  pageNum.value = p
  load()
}

onMounted(load)
</script>

<style scoped>
.list { min-height: 160px; }
.note {
  display: flex; gap: 12px; padding: 14px 6px;
  border-bottom: 1px solid var(--line-soft); cursor: pointer;
  transition: background 0.15s ease;
}
.note:last-child { border-bottom: none; }
.note:hover { background: #f8fbfa; }
.note-dot {
  width: 8px; height: 8px; border-radius: 50%; margin-top: 8px; flex-shrink: 0;
  background: transparent;
}
.note.unread .note-dot { background: var(--accent); box-shadow: 0 0 0 3px rgba(181, 154, 97, 0.16); }
.note-main { flex: 1; min-width: 0; }
.note-head { display: flex; align-items: center; gap: 8px; }
.note-title { font-size: 14px; font-weight: 600; color: var(--ink); }
.note.unread .note-title { color: var(--brand-800); }
.note-content { font-size: 13px; color: var(--ink-2); line-height: 1.7; margin-top: 4px; }
.note-time { font-size: 11.5px; color: var(--ink-3); margin-top: 6px; }
</style>
