<template>
  <div>
    <section class="hero">
      <div class="hero-main">
        <p class="hero-eyebrow">任务协同 · 我的待办</p>
        <h2>把分配给我的事推进下去</h2>
        <p class="hero-sub">这里汇总了所有项目中分配给我的任务,按优先级与截止时间排序,逾期与前置未完成的任务均已高亮提醒。</p>
        <div class="hero-ops">
          <el-button type="primary" size="small" @click="$router.push('/projects')">去项目管理</el-button>
          <el-button size="small" plain :loading="loading" @click="load">刷新任务</el-button>
        </div>
      </div>
      <div class="hero-ring">
        <el-progress type="circle" :percentage="doneRate" :width="104" :stroke-width="9"
          :color="doneRate === 100 ? '#4f795d' : '#7d9b8a'">
          <template #default>
            <div class="ring-num">{{ doneRate }}<span>%</span></div>
            <div class="ring-label">我的完成率</div>
          </template>
        </el-progress>
        <div class="ring-foot">已完成 {{ doneCount }} / {{ tasks.length }}</div>
      </div>
    </section>

    <div class="tiles">
      <button v-for="s in statTiles" :key="s.key" type="button" class="tile"
        :class="[{ active: filter === s.key }, s.tone]" @click="filter = s.key">
        <span class="tile-num">{{ s.value }}</span>
        <span class="tile-label">{{ s.label }}</span>
      </button>
    </div>

    <el-card class="page-card">
      <template #header>
        <div class="card-head">
          <div class="card-title">
            任务清单
            <span class="dim card-sub">{{ filterLabel }} · 共 {{ filteredTasks.length }} 项</span>
          </div>
          <div class="head-right">
            <el-switch v-model="onlyOverdue" active-text="只看逾期" size="small" />
          </div>
        </div>
      </template>

      <div v-loading="loading" class="list">
        <div v-for="t in filteredTasks" :key="t.id" class="task-row"
          :class="{ overdue: t.overdue, done: t.status === 'DONE' }">
          <span class="prio-bar" :class="`p${t.priority || 2}`" :title="`优先级:${prioLabel(t.priority)}`" />
          <div class="row-main">
            <div class="row-title">
              <b>{{ t.title }}</b>
              <el-tag size="small" effect="light" :type="prioType(t.priority)">{{ prioLabel(t.priority) }}</el-tag>
              <el-tag v-if="t.overdue" size="small" type="danger" effect="dark">已逾期</el-tag>
              <el-tag v-if="t.dependBlocked" size="small" type="info" effect="plain">待前置</el-tag>
              <span v-if="t.status === 'DONE'" class="done-mark">已完成</span>
            </div>
            <div class="row-meta">
              <span class="proj" @click="goProject(t)">{{ t.projectName || '未知项目' }}</span>
              <span v-if="t.milestoneName" class="dot">{{ t.milestoneName }}</span>
              <span v-if="t.dependOnTitle" class="dot dep">前置:{{ t.dependOnTitle }}</span>
            </div>
            <div v-if="t.outcome" class="row-outcome">成果:{{ t.outcome }}</div>
          </div>
          <div class="row-side">
            <span class="due" :class="{ overdue: t.overdue }">{{ dueText(t) }}</span>
            <el-tag size="small" effect="light" :type="statusType(t.status)">{{ statusLabel(t.status) }}</el-tag>
          </div>
          <div class="row-actions">
            <el-button v-if="t.status !== 'DONE'" link type="success" :disabled="t.dependBlocked"
              @click="onDone(t)">完成</el-button>
            <el-button link type="primary" @click="goProject(t)">查看项目</el-button>
          </div>
        </div>
        <EmptyState v-if="!loading && !filteredTasks.length" title="暂无待办任务"
          description="当团队把任务分配给你,或在任务看板认领任务后,会出现在这里。" icon="List" />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import EmptyState from '../components/EmptyState.vue'
import { getMyTasks, completeTask } from '../api'

const router = useRouter()
const loading = ref(false)
const tasks = ref([])
const filter = ref('all')
const onlyOverdue = ref(false)

const doneCount = computed(() => tasks.value.filter(t => t.status === 'DONE').length)
const doneRate = computed(() =>
  tasks.value.length ? Math.round(doneCount.value * 100 / tasks.value.length) : 0
)

const statTiles = computed(() => [
  { key: 'all', label: '全部任务', value: tasks.value.length, tone: 'brand' },
  { key: 'TODO', label: '待办', value: tasks.value.filter(t => t.status === 'TODO').length, tone: 'muted' },
  { key: 'IN_PROGRESS', label: '进行中', value: tasks.value.filter(t => t.status === 'IN_PROGRESS').length, tone: 'info' },
  { key: 'overdue', label: '已逾期', value: tasks.value.filter(t => t.overdue).length, tone: 'danger' },
  { key: 'DONE', label: '已完成', value: doneCount.value, tone: 'success' },
])

const filterLabel = computed(() => statTiles.value.find(s => s.key === filter.value)?.label || '全部任务')

const filteredTasks = computed(() => {
  let list = tasks.value
  if (filter.value === 'overdue') list = list.filter(t => t.overdue)
  else if (filter.value !== 'all') list = list.filter(t => t.status === filter.value)
  if (onlyOverdue.value) list = list.filter(t => t.overdue)
  return list
})

const prioLabel = p => ({ 1: '高', 2: '中', 3: '低' }[p] || '中')
const prioType = p => ({ 1: 'danger', 2: 'warning', 3: 'info' }[p] || 'info')
const statusLabel = s => ({ TODO: '待办', IN_PROGRESS: '进行中', DONE: '已完成' }[s] || s)
const statusType = s => ({ TODO: 'info', IN_PROGRESS: 'primary', DONE: 'success' }[s] || 'info')

const dayDiff = iso => {
  if (!iso) return null
  const target = new Date(String(iso).replace(' ', 'T'))
  if (Number.isNaN(target.getTime())) return null
  const today = new Date()
  const a = Date.UTC(target.getFullYear(), target.getMonth(), target.getDate())
  const b = Date.UTC(today.getFullYear(), today.getMonth(), today.getDate())
  return Math.round((a - b) / 86400000)
}

const dueText = t => {
  if (!t.deadline) return '未设置截止'
  const diff = dayDiff(t.deadline)
  if (t.status === 'DONE') return (t.deadline || '').slice(0, 16).replace('T', ' ')
  if (diff === null) return (t.deadline || '').slice(0, 16).replace('T', ' ')
  if (diff < 0) return `逾期 ${-diff} 天`
  if (diff === 0) return '今天截止'
  return `剩余 ${diff} 天`
}

const goProject = t => router.push(`/projects/${t.projectId}`)

const load = async () => {
  loading.value = true
  try {
    const { data } = await getMyTasks()
    tasks.value = data || []
  } catch { /* 拦截器已提示 */ } finally {
    loading.value = false
  }
}

const onDone = t => {
  ElMessageBox.prompt(`完成任务「${t.title}」,可填写成果说明`, '完成任务', {
    inputType: 'textarea',
    inputPlaceholder: '简要说明任务产出,如:已完成需求文档并归档(可留空)',
    inputValidator: v => !v || v.length <= 2000 || '成果说明不超过 2000 字',
    confirmButtonText: '确认完成',
    type: 'success',
  }).then(async ({ value }) => {
    try {
      await completeTask(t.id, value && value.trim() ? value.trim() : null)
      ElMessage.success('任务已完成')
      load()
    } catch { /* 拦截器已提示 */ }
  }).catch(() => {})
}

onMounted(load)
</script>

<style scoped>
.hero {
  position: relative; overflow: hidden; margin-bottom: 16px;
  padding: 24px 28px; border-radius: var(--radius-lg);
  display: flex; align-items: center; justify-content: space-between; gap: 24px;
  background:
    radial-gradient(circle at 88% 12%, rgba(181, 154, 97, 0.24), transparent 15rem),
    radial-gradient(circle at 66% 130%, rgba(120, 133, 141, 0.2), transparent 18rem),
    linear-gradient(120deg, var(--brand-900) 0%, var(--brand-700) 64%, var(--brand-600) 100%);
  box-shadow: 0 14px 34px rgba(10, 63, 57, 0.24);
}
.hero-main { position: relative; z-index: 1; min-width: 0; }
.hero-eyebrow { font-size: 12px; letter-spacing: 1px; color: rgba(255, 255, 255, 0.55); }
.hero h2 { font-size: 24px; font-weight: 700; color: #fff; margin-top: 6px; letter-spacing: 0.5px; }
.hero-sub { margin-top: 8px; font-size: 13px; color: rgba(255, 255, 255, 0.72); max-width: 52em; line-height: 1.7; }
.hero-ops { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 16px; }
.hero-ops .el-button--primary { background: #fff; border-color: #fff; color: var(--brand-700); }
.hero-ops .el-button--primary:hover { background: var(--accent); border-color: var(--accent); color: var(--brand-900); }
.hero-ops .el-button.is-plain { background: rgba(255, 255, 255, 0.1); border-color: rgba(255, 255, 255, 0.28); color: #fff; }
.hero-ops .el-button.is-plain:hover { background: rgba(255, 255, 255, 0.2); border-color: rgba(255, 255, 255, 0.5); color: #fff; }
.hero-ring { position: relative; z-index: 1; flex-shrink: 0; text-align: center; }
.hero-ring :deep(.el-progress-circle__track) { stroke: rgba(255, 255, 255, 0.18); }
.ring-num { font-size: 22px; font-weight: 700; color: #fff; font-variant-numeric: tabular-nums; line-height: 1; }
.ring-num span { font-size: 12px; font-weight: 500; }
.ring-label { margin-top: 4px; font-size: 11px; color: rgba(255, 255, 255, 0.72); }
.ring-foot { margin-top: 8px; font-size: 11.5px; color: rgba(255, 255, 255, 0.66); }

.tiles { display: grid; grid-template-columns: repeat(5, 1fr); gap: 12px; margin-bottom: 16px; }
.tile {
  --tile-accent: var(--brand-500);
  position: relative; overflow: hidden; text-align: left; font: inherit; cursor: pointer;
  background: var(--card); border: 1px solid var(--line); border-radius: var(--radius);
  padding: 14px 16px; display: flex; flex-direction: column; gap: 2px;
  transition: transform var(--motion-fast) var(--ease-out), box-shadow var(--motion-fast) ease,
    border-color var(--motion-fast) ease;
}
.tile::before {
  content: ''; position: absolute; left: 0; top: 12px; bottom: 12px; width: 3px; border-radius: 0 9px 9px 0;
  background: var(--tile-accent); opacity: 0; transform: scaleY(0.4);
  transition: opacity var(--motion-fast) ease, transform var(--motion-fast) var(--ease-out);
}
.tile.muted { --tile-accent: #a7b8b2; }
.tile.info { --tile-accent: var(--info); }
.tile.danger { --tile-accent: #c2554f; }
.tile.success { --tile-accent: var(--success); }
.tile:hover { transform: translateY(-2px); border-color: var(--brand-100); box-shadow: var(--shadow-1); }
.tile.active { border-color: var(--brand-300); background: linear-gradient(135deg, #fff 70%, var(--brand-50)); box-shadow: var(--shadow-1); }
.tile.active::before { opacity: 1; transform: scaleY(1); }
.tile-num { font-size: 24px; font-weight: 700; color: var(--ink); font-variant-numeric: tabular-nums; line-height: 1.15; }
.tile-label { font-size: 12px; color: var(--ink-2); }

.card-head { display: flex; justify-content: space-between; align-items: center; }
.card-title { font-weight: 600; color: var(--ink); }
.card-sub { font-size: 12px; font-weight: 400; margin-left: 8px; }
.head-right { display: flex; align-items: center; gap: 10px; }

.list { min-height: 160px; }
.task-row {
  position: relative; display: flex; align-items: center; gap: 14px;
  padding: 13px 12px 13px 16px; border-bottom: 1px solid var(--line-soft);
  border-radius: var(--radius-sm);
  transition: background var(--motion-fast) ease, transform var(--motion-fast) var(--ease-out);
}
.task-row:last-child { border-bottom: none; }
.task-row:hover { background: linear-gradient(90deg, var(--brand-50), transparent 70%); transform: translateX(2px); }
.task-row.overdue { background: linear-gradient(90deg, #fdf3f2, #fffdfc 62%); }
.task-row.overdue:hover { background: linear-gradient(90deg, #fbeceb, #fff 72%); }
.task-row.done { opacity: 0.72; }
.prio-bar { width: 4px; align-self: stretch; border-radius: 4px; flex-shrink: 0; background: #c9d6d1; }
.prio-bar.p1 { background: linear-gradient(180deg, #d4675f, #b8463f); }
.prio-bar.p2 { background: linear-gradient(180deg, #e0b46a, #c99a45); }
.prio-bar.p3 { background: linear-gradient(180deg, #b9c8c3, #9dafaa); }
.row-main { flex: 1; min-width: 0; }
.row-title { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.row-title b { font-size: 14px; color: var(--ink); }
.done-mark { font-size: 12px; color: var(--success); }
.row-meta { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; margin-top: 5px; font-size: 12px; color: var(--ink-2); }
.row-meta .dot::before { content: '·'; margin-right: 6px; color: #c2cec9; }
.proj { color: var(--brand-700); cursor: pointer; font-weight: 500; }
.proj:hover { text-decoration: underline; }
.row-meta .dep { color: #8a5a09; }
.row-outcome {
  margin-top: 6px; padding: 5px 9px; border-radius: 6px; background: var(--brand-50);
  color: var(--ink-2); font-size: 12px; line-height: 1.6;
}
.row-side { display: flex; flex-direction: column; align-items: flex-end; gap: 6px; flex-shrink: 0; }
.due { font-size: 12px; color: var(--ink-2); font-variant-numeric: tabular-nums; }
.due.overdue { color: #b4453f; font-weight: 600; }
.row-actions { display: flex; flex-direction: column; align-items: flex-end; gap: 2px; flex-shrink: 0; }
</style>
