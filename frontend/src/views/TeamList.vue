<template>
  <div>
    <PageHeader :title="pageTitle" :subtitle="pageSubtitle" icon="UserFilled">
      <template #actions>
        <el-button plain @click="load">刷新</el-button>
        <el-button v-if="isStudent" type="primary" @click="openCreate"><el-icon><Plus /></el-icon>创建团队</el-button>
      </template>
    </PageHeader>

    <el-card class="page-card filter-card" shadow="never">
      <div class="filter-toolbar">
        <el-input v-model="query.keyword" placeholder="搜索团队名称 / 简介" clearable class="filter-input"
          @keyup.enter="load" @clear="load">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-select v-model="query.status" placeholder="招募状态" aria-label="招募状态" clearable class="filter-select" @change="reload">
          <el-option label="招募中" value="RECRUITING" />
          <el-option label="已满员" value="FULL" />
          <el-option label="已关闭" value="CLOSED" />
        </el-select>
        <el-select v-model="query.type" placeholder="团队类型" aria-label="团队类型" clearable class="filter-select" @change="reload">
          <el-option label="竞赛组队" value="COMPETITION" />
          <el-option label="自定义项目" value="CUSTOM" />
        </el-select>
        <el-select v-if="!inMyTeams" v-model="query.category" placeholder="竞赛类别" aria-label="竞赛类别" clearable class="filter-select" @change="reload">
          <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
        </el-select>
        <el-button type="primary" @click="load">搜索</el-button>
        <div class="toolbar-spacer" />
        <span class="result-count">共 <b>{{ total }}</b> 个团队</span>
      </div>
    </el-card>

    <el-card v-if="inMyTeams" class="page-card scope-bar" shadow="never">
      <div class="scope-inner">
        <el-icon class="scope-icon"><UserFilled /></el-icon>
        <div class="scope-text">
          <b>{{ scopeLabel }}</b>
          <span class="dim">仅显示{{ myScope === 'created' ? '我创建' : '我加入' }}的团队</span>
        </div>
        <el-button link type="primary" @click="clearScope">查看全部团队</el-button>
      </div>
    </el-card>

    <el-card v-if="scopeId" class="page-card scope-bar" shadow="never">
      <div class="scope-inner">
        <el-icon class="scope-icon"><Trophy /></el-icon>
        <div class="scope-text">
          <b>{{ scopeName || '指定竞赛' }}</b>
          <span class="dim">仅显示该竞赛下的组队团队</span>
        </div>
        <el-button link type="primary" @click="clearScope">查看全部团队</el-button>
      </div>
    </el-card>

    <div class="content-grid" v-loading="loading">
      <template v-for="t in displayTeams" :key="t.id">
        <ClosedFoldBar v-if="t.divider" :title="`已关闭 · ${t.count} 个团队`"
          hint="团队已停止招募,展开仅用于回顾" :expanded="showClosed"
          @toggle="showClosed = !showClosed" />
        <article v-else class="team-card hoverable" :class="{ 'is-comp': t.type === 'COMPETITION' }"
          role="link" tabindex="0"
          @click="$router.push(`/teams/${t.id}`)"
          @keyup.enter="$router.push(`/teams/${t.id}`)"
          @keyup.space.prevent="$router.push(`/teams/${t.id}`)">
          <div class="team-head">
            <b class="team-name">{{ t.name }}</b>
            <el-tag :type="statusType(t.status)" size="small" effect="light">{{ statusLabel(t.status) }}</el-tag>
          </div>
          <div class="team-meta">
            <el-tag size="small" effect="plain" :type="t.type === 'COMPETITION' ? 'warning' : 'primary'">
              {{ t.type === 'COMPETITION' ? '竞赛组队' : '自定义项目' }}
            </el-tag>
            <span v-if="t.competitionName" class="team-comp">{{ t.competitionName }}</span>
          </div>
          <div class="team-desc">{{ t.description || '暂无介绍' }}</div>
          <div class="team-foot">
            <span class="leader"><el-icon><Avatar /></el-icon>负责人:{{ t.leaderName }}</span>
            <span class="size" :class="{ full: t.currentSize >= t.maxSize }">
              <el-icon><User /></el-icon>{{ t.currentSize }}/{{ t.maxSize }} 人
            </span>
          </div>
        </article>
      </template>
    </div>

    <EmptyState v-if="!loading && !teams.length" title="暂无团队"
      description="还没有符合条件的团队,换个筛选条件试试,或者自己创建一个团队开始组队。"
      icon="UserFilled">
      <template #action>
        <el-button v-if="isStudent" type="primary" @click="openCreate">创建团队</el-button>
      </template>
    </EmptyState>

    <div class="pagination-bar" v-if="!inMyTeams && total > query.pageSize">
      <el-pagination background layout="prev, pager, next" :total="total"
        :page-size="query.pageSize" :current-page="query.pageNum" @current-change="onPage" />
    </div>

    <el-dialog v-model="createVisible" title="创建团队" width="520px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="团队名称" prop="name">
          <el-input v-model="form.name" maxlength="100" />
        </el-form-item>
        <el-form-item label="团队类型" prop="type">
          <el-radio-group v-model="form.type">
            <el-radio value="COMPETITION">竞赛组队</el-radio>
            <el-radio value="CUSTOM">自定义项目</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.type === 'COMPETITION'" label="选择竞赛" prop="competitionId">
          <el-select v-model="form.competitionId" placeholder="请选择竞赛" style="width:100%" @change="onCompetitionChange">
            <el-option v-for="c in competitions" :key="c.id" :label="c.name" :value="c.id"
              :disabled="!!signUpState(c)">
              <div class="comp-opt">
                <span>{{ c.name }}</span>
                <span class="comp-opt-side">
                  <span v-if="c.category" class="dim">{{ c.category }}</span>
                  <span v-if="signUpState(c)" class="comp-off">{{ signUpState(c) }}</span>
                  <span v-else class="dim">限 {{ c.maxTeamSize || 5 }} 人</span>
                </span>
              </div>
            </el-option>
          </el-select>
          <div v-if="selectedCompetition" class="comp-tip">
            {{ selectedCompetition.category || '未分类' }} · 报名
            {{ fmtTime(selectedCompetition.signUpStart) }} ~ {{ fmtTime(selectedCompetition.signUpEnd) }} ·
            队伍上限 {{ selectedCompetition.maxTeamSize || '不限' }} 人
          </div>
        </el-form-item>
        <el-form-item label="最大人数" prop="maxSize">
          <el-input-number v-model="form.maxSize" :min="2" :max="50" />
        </el-form-item>
        <el-form-item label="团队介绍">
          <el-input v-model="form.description" type="textarea" :rows="3" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="onCreate">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getTeams, createTeam, getCompetitions, getMyCreatedTeams, getMyJoinedTeams } from '../api'
import { useAuthStore } from '../store/auth'
import ClosedFoldBar from '../components/ClosedFoldBar.vue'
import { useClosedFold } from '../composables/useClosedFold'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const isStudent = computed(() => ['STUDENT', 'LEADER'].includes(auth.user?.role))

const teams = ref([])
const total = ref(0)
const loading = ref(false)
const competitions = ref([])
const createVisible = ref(false)
const creating = ref(false)
const formRef = ref()
const scopeId = ref(route.query.competitionId ? String(route.query.competitionId) : '')
const scopeName = computed(() =>
  competitions.value.find(c => String(c.id) === scopeId.value)?.name || '')
// 我的团队视图:/my-teams 默认展示我加入的团队,?scope=created 切换为我创建的团队
const myScope = ref(route.name === 'MyTeams'
  ? (route.query.scope === 'created' ? 'created' : 'joined')
  : (['joined', 'created'].includes(route.query.scope) ? String(route.query.scope) : ''))
const inMyTeams = computed(() => myScope.value === 'joined' || myScope.value === 'created')
const scopeLabel = computed(() => myScope.value === 'created' ? '我创建的团队' : '我加入的团队')
const pageTitle = computed(() => !inMyTeams.value ? '团队广场'
  : (myScope.value === 'created' ? '我创建的团队' : '我的团队'))
const pageSubtitle = computed(() => inMyTeams.value
  ? '仅展示与我相关的团队,可随时切换回团队广场查看全部'
  : '发现正在招人的队伍,看看是否与你的技能和目标契合')
const categories = computed(() =>
  [...new Set(competitions.value.map(c => c.category).filter(Boolean))])
const query = reactive({
  keyword: '', status: '', type: '', category: '',
  competitionId: scopeId.value, pageNum: 1, pageSize: 12,
})
const form = reactive({ name: '', type: 'COMPETITION', competitionId: null, maxSize: 5, description: '' })
const rules = {
  name: [{ required: true, message: '请输入团队名称', trigger: 'blur' }],
  competitionId: [{ required: true, message: '请选择竞赛', trigger: 'change' }],
}

const statusLabel = s => ({ RECRUITING: '招募中', FULL: '已满员', CLOSED: '已关闭' }[s] || s)
const statusType = s => ({ RECRUITING: 'success', FULL: 'warning', CLOSED: 'info' }[s] || 'info')

// 已关闭团队默认折叠,和竞赛中心的已截止竞赛保持一致
const { expanded: showClosed, items: displayTeams } = useClosedFold(teams, t => t.status === 'CLOSED', {
  forceFlat: () => query.status === 'CLOSED',
})

const parseTime = v => (v ? new Date(String(v).replace('T', ' ').replace(/-/g, '/')) : null)
const fmtTime = v => (v ? String(v).replace('T', ' ').slice(0, 16) : '不限')
const signUpState = c => {
  if (c.status === 'OFFLINE') return '已下架'
  const now = Date.now()
  const start = parseTime(c.signUpStart)
  const end = parseTime(c.signUpEnd)
  if (start && now < start.getTime()) return '未开始报名'
  if (end && now > end.getTime()) return '报名已截止'
  return ''
}
const selectedCompetition = computed(() => competitions.value.find(c => c.id === form.competitionId) || null)

const onCompetitionChange = id => {
  const c = competitions.value.find(x => x.id === id)
  if (c?.maxTeamSize && form.maxSize > c.maxTeamSize) form.maxSize = c.maxTeamSize
}

// 空字符串参数会被后端当作过滤条件,发送前剔除
const clean = o => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== '' && v !== null && v !== undefined))

const load = async () => {
  loading.value = true
  try {
    if (inMyTeams.value) {
      const { data } = myScope.value === 'created' ? await getMyCreatedTeams() : await getMyJoinedTeams()
      let list = data || []
      const k = (query.keyword || '').trim().toLowerCase()
      if (k) {
        list = list.filter(t => (t.name || '').toLowerCase().includes(k) ||
          (t.description || '').toLowerCase().includes(k))
      }
      if (query.status) list = list.filter(t => t.status === query.status)
      if (query.type) list = list.filter(t => t.type === query.type)
      teams.value = list
      total.value = list.length
    } else {
      const { data } = await getTeams(clean(query))
      teams.value = data.list
      total.value = data.total
    }
  } catch { /* 拦截器已提示 */ } finally { loading.value = false }
}

const reload = () => {
  query.pageNum = 1
  load()
}

// 从竞赛中心「去组队」进入时,按竞赛收窄列表;直接进入团队广场则显示全部
watch(() => route.query.competitionId, v => {
  scopeId.value = v ? String(v) : ''
  query.competitionId = scopeId.value
  reload()
})

// 在团队广场与「我的团队」之间切换时重新加载对应数据
watch(() => [route.name, route.query.scope], () => {
  myScope.value = route.name === 'MyTeams'
    ? (route.query.scope === 'created' ? 'created' : 'joined')
    : (['joined', 'created'].includes(route.query.scope) ? String(route.query.scope) : '')
  reload()
})

const clearScope = () => router.push('/teams')

const openCreate = () => {
  const c = competitions.value.find(x => String(x.id) === scopeId.value)
  if (c) {
    form.type = 'COMPETITION'
    form.competitionId = c.id
    if (c.maxTeamSize && form.maxSize > c.maxTeamSize) form.maxSize = c.maxTeamSize
  }
  createVisible.value = true
}

const onPage = p => {
  query.pageNum = p
  load()
}

const onCreate = () => {
  formRef.value.validate(async valid => {
    if (!valid) return
    creating.value = true
    try {
      await createTeam({ ...form, competitionId: form.type === 'COMPETITION' ? form.competitionId : null })
      ElMessage.success('创建成功')
      createVisible.value = false
      Object.assign(form, { name: '', maxSize: 5, description: '' })
      load()
    } catch { /* 拦截器已提示 */ } finally {
      creating.value = false
    }
  })
}

onMounted(async () => {
  load()
  try {
    const { data } = await getCompetitions()
    competitions.value = data
  } catch { /* 忽略 */ }
})
</script>

<style scoped>
.filter-card { margin-bottom: 16px; }
.scope-bar { margin-bottom: 16px; border-left: 3px solid var(--brand-500); }
.scope-inner { display: flex; align-items: center; gap: 12px; }
.scope-icon { color: var(--brand-600); font-size: 18px; }
.scope-text { display: flex; align-items: baseline; gap: 10px; flex: 1; flex-wrap: wrap; }
.scope-text b { color: var(--ink); font-size: 14px; }
.team-card {
  cursor: pointer; position: relative; overflow: hidden;
  border-radius: var(--radius-lg); background: var(--card);
  border: 1px solid var(--line); box-shadow: var(--shadow-1);
  padding: 18px 20px 16px; transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}
.team-card::before {
  content: ''; position: absolute; top: 0; left: 0; right: 0; height: 3px;
  background: linear-gradient(90deg, var(--brand-500), var(--brand-300), var(--accent));
}
.team-card::after {
  content: ''; position: absolute; inset: 0; pointer-events: none;
  background: linear-gradient(115deg, transparent 25%, rgba(255, 255, 255, 0.58) 48%, transparent 70%);
  transform: translateX(-125%); transition: transform 0.65s var(--ease-out);
}
.team-card.is-comp::before { background: linear-gradient(90deg, var(--accent), #c8b58a, var(--clay)); }
.team-card:hover::after { transform: translateX(125%); }
.team-card:hover { transform: translateY(-3px); box-shadow: var(--shadow-2); border-color: var(--brand-100); }
.team-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 10px; }
.team-name { font-size: 16px; color: var(--ink); line-height: 1.4; }
.team-meta { margin: 10px 0; display: flex; gap: 8px; align-items: center; flex-wrap: wrap; }
.team-comp { color: var(--ink-2); font-size: 12px; }
.team-desc {
  color: var(--ink-2); font-size: 13px; min-height: 40px; line-height: 1.6; overflow: hidden;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical;
}
.team-foot {
  display: flex; justify-content: space-between; align-items: center;
  color: var(--ink-3); font-size: 12px; margin-top: 14px;
  padding-top: 12px; border-top: 1px dashed var(--line);
}
.team-foot .leader { display: inline-flex; align-items: center; gap: 5px; }
.team-foot .size { display: inline-flex; align-items: center; gap: 4px; font-weight: 600; color: var(--brand-600); }
.team-foot .size.full { color: var(--accent-strong); }
.comp-opt { display: flex; justify-content: space-between; align-items: center; gap: 12px; }
.comp-opt-side { display: inline-flex; align-items: center; gap: 8px; font-size: 12px; }
.comp-off { color: #c0392b; }
.comp-tip { font-size: 12px; color: var(--ink-2); line-height: 1.7; margin-top: 2px; }
</style>
