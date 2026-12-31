<template>
  <div>
    <PageHeader title="竞赛中心" subtitle="平台已登记的学科竞赛与赛事窗口,组队前先看这里" icon="Trophy">
      <template #actions>
        <el-button plain @click="load">刷新</el-button>
        <el-button v-if="isAdmin" type="primary" @click="openCreate">新增竞赛</el-button>
      </template>
    </PageHeader>

    <div class="grid" v-loading="loading">
      <template v-for="c in displayList" :key="c.id">
        <ClosedFoldBar v-if="c.divider" :title="`已报名截止 · ${c.count} 项`"
          hint="报名截止后无法再组队,展开仅用于回顾" :expanded="showEnded"
          @toggle="showEnded = !showEnded" />
        <article v-else class="comp-card hoverable" :class="{ ended: endedOf(c) }">
          <div class="comp-top">
            <span class="comp-badge" :class="statusOf(c).cls">{{ statusOf(c).label }}</span>
            <span class="comp-size" v-if="c.season || c.category">
              {{ c.season ? c.season + ' 赛季' : '' }}{{ c.season && c.category ? ' · ' : '' }}{{ c.category || '' }}
            </span>
          </div>
          <h3 class="comp-name">{{ c.name }}</h3>
          <p class="comp-desc">{{ c.description || '暂无赛事说明' }}</p>

          <div class="comp-timeline">
            <div class="tl-item">
              <span class="tl-dot" :class="{ done: passed(c.signUpStart), active: inWindow(c) }" />
              <div class="tl-text">
                <b>报名开始</b>
                <span>{{ fmt(c.signUpStart) }}</span>
              </div>
            </div>
            <div class="tl-line" :class="{ done: passed(c.signUpEnd) }" />
            <div class="tl-item">
              <span class="tl-dot" :class="{ done: passed(c.signUpEnd), active: inWindow(c) }" />
              <div class="tl-text">
                <b>报名截止</b>
                <span>{{ fmt(c.signUpEnd) }}</span>
              </div>
            </div>
          </div>

          <div class="comp-foot">
            <span class="dim">最多 {{ c.maxTeamSize }} 人/队 · {{ windowText(c) }}</span>
            <div class="comp-ops">
              <el-button v-if="isAdmin" link type="primary" @click="openEdit(c)">编辑</el-button>
              <el-button v-if="isAdmin" link :type="c.status === 'OFFLINE' ? 'success' : 'warning'"
                @click="toggleStatus(c)">{{ c.status === 'OFFLINE' ? '上架' : '下架' }}</el-button>
              <el-button v-if="isAdmin" link type="danger" @click="remove(c)">删除</el-button>
              <el-button size="small" type="primary" plain :disabled="!canJoin(c)" :title="joinTip(c)"
                @click="$router.push({ path: '/teams', query: { competitionId: c.id } })">去组队</el-button>
            </div>
          </div>
        </article>
      </template>

      <EmptyState v-if="!loading && !competitions.length" title="暂无竞赛信息"
        description="平台还没有登记任何竞赛,可以在「团队广场」直接创建自定义团队开始组队。" icon="Trophy" />
    </div>

    <!-- 新增 / 编辑 -->
    <el-dialog v-model="dialog" :title="editing ? '编辑竞赛' : '新增竞赛'" width="520px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="92px">
        <el-form-item label="竞赛名称" prop="name">
          <el-input v-model="form.name" placeholder="如:2027 年中国国际大学生创新大赛" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item label="赛季" prop="season">
          <el-input v-model="form.season" placeholder="如:2026 或 2026-2027" maxlength="30" show-word-limit />
        </el-form-item>
        <el-form-item label="竞赛类别" prop="category">
          <el-select v-model="form.category" placeholder="选择或输入类别" allow-create filterable clearable style="width:100%">
            <el-option v-for="item in categories" :key="item" :label="item" :value="item" />
          </el-select>
        </el-form-item>
        <el-form-item label="赛事说明" prop="description">
          <el-input v-model="form.description" type="textarea" :rows="4" maxlength="2000" show-word-limit
            placeholder="赛制、参赛要求、评审维度等" />
        </el-form-item>
        <el-form-item label="报名开始" prop="signUpStart">
          <el-date-picker v-model="form.signUpStart" type="datetime" placeholder="选择开始时间" style="width:100%"
            value-format="YYYY-MM-DDTHH:mm:ss" />
        </el-form-item>
        <el-form-item label="报名截止" prop="signUpEnd">
          <el-date-picker v-model="form.signUpEnd" type="datetime" placeholder="选择截止时间" style="width:100%"
            value-format="YYYY-MM-DDTHH:mm:ss" />
        </el-form-item>
        <el-form-item label="队伍人数上限" prop="maxTeamSize">
          <el-input-number v-model="form.maxTeamSize" :min="1" :max="100" style="width:100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '../components/PageHeader.vue'
import EmptyState from '../components/EmptyState.vue'
import ClosedFoldBar from '../components/ClosedFoldBar.vue'
import { useClosedFold } from '../composables/useClosedFold'
import { getCompetitions, createCompetition, updateCompetition, deleteCompetition, updateCompetitionStatus } from '../api'
import { useAuthStore } from '../store/auth'

const auth = useAuthStore()
const isAdmin = computed(() => auth.user?.role === 'ADMIN')
const isStudent = computed(() => ['STUDENT', 'LEADER'].includes(auth.user?.role))
// 只有学生在报名窗口内且竞赛在架时才能去组队
const canJoin = c => isStudent.value && c.status !== 'OFFLINE' && inWindow(c)
const joinTip = c => {
  if (!isStudent.value) return '仅学生可创建或加入团队'
  if (c.status === 'OFFLINE') return '竞赛已下架'
  if (!inWindow(c)) return passed(c.signUpEnd) ? '报名已截止' : '报名未开始'
  return '去团队广场组队'
}

const competitions = ref([])
const loading = ref(false)
const dialog = ref(false)
const editing = ref(null)
const saving = ref(false)
const formRef = ref()
const categories = ['创新创业', '程序设计', '数学建模', '学科竞赛', '人工智能', '电子设计']
const form = reactive({ name: '', season: '', category: '', description: '', signUpStart: '', signUpEnd: '', maxTeamSize: 5 })
const rules = {
  name: [{ required: true, message: '请输入竞赛名称', trigger: 'blur' }],
}

const fmt = v => (v ? String(v).replace('T', ' ').slice(0, 16) : '未设置')
const passed = v => !!v && new Date(v).getTime() < Date.now()
const inWindow = c => c.signUpStart && c.signUpEnd
  && new Date(c.signUpStart).getTime() <= Date.now()
  && new Date(c.signUpEnd).getTime() >= Date.now()

// 报名已截止的竞赛默认收起,仅保留「回顾」入口
const endedOf = c => passed(c.signUpEnd)
const { expanded: showEnded, items: displayList } = useClosedFold(competitions, endedOf, {
  dividerId: '__ended__',
})

const statusOf = c => {
  if (c.status === 'OFFLINE') return { label: '已下架', cls: 'offline' }
  if (inWindow(c)) return { label: '报名中', cls: 'open' }
  if (passed(c.signUpEnd)) return { label: '报名已截止', cls: 'closed' }
  return { label: '报名未开始', cls: 'soon' }
}

const windowText = c => {
  if (inWindow(c)) return '进行中'
  if (passed(c.signUpEnd)) return '已结束'
  if (c.signUpStart) return `距开始 ${daysLeft(c.signUpStart)} 天`
  return '待公布'
}

const daysLeft = v => Math.max(0, Math.ceil((new Date(v).getTime() - Date.now()) / 86400000))

const load = async () => {
  loading.value = true
  try {
    const { data } = await getCompetitions()
    competitions.value = data || []
  } catch { /* 拦截器已提示 */ } finally {
    loading.value = false
  }
}

const openCreate = () => {
  editing.value = null
  Object.assign(form, { name: '', season: '', category: '', description: '', signUpStart: '', signUpEnd: '', maxTeamSize: 5 })
  dialog.value = true
}

const openEdit = c => {
  editing.value = c
  Object.assign(form, {
    name: c.name,
    season: c.season || '',
    category: c.category || '',
    description: c.description || '',
    signUpStart: c.signUpStart || '',
    signUpEnd: c.signUpEnd || '',
    maxTeamSize: c.maxTeamSize || 5,
  })
  dialog.value = true
}

const toggleStatus = async c => {
  const offline = c.status !== 'OFFLINE'
  try {
    await ElMessageBox.confirm(
      offline ? `下架后学生将无法看到「${c.name}」,已关联的团队不受影响。确定下架吗?`
        : `确定重新上架「${c.name}」吗?`,
      offline ? '下架确认' : '上架确认',
      { type: 'warning' },
    )
  } catch { return }
  try {
    await updateCompetitionStatus(c.id, offline ? 'OFFLINE' : 'PUBLISHED')
    ElMessage.success(offline ? '竞赛已下架' : '竞赛已上架')
    load()
  } catch { /* 拦截器已提示 */ }
}

const save = () => {
  formRef.value.validate(async valid => {
    if (!valid) return
    saving.value = true
    try {
      if (editing.value) {
        await updateCompetition(editing.value.id, { ...form })
        ElMessage.success('竞赛信息已更新')
      } else {
        await createCompetition({ ...form })
        ElMessage.success('竞赛已创建')
      }
      dialog.value = false
      load()
    } catch { /* 拦截器已提示 */ } finally {
      saving.value = false
    }
  })
}

const remove = async c => {
  try {
    await ElMessageBox.confirm(`确定删除竞赛「${c.name}」吗?`, '删除确认', { type: 'warning' })
  } catch { return }
  try {
    await deleteCompetition(c.id)
    ElMessage.success('竞赛已删除')
    load()
  } catch { /* 拦截器已提示 */ }
}

onMounted(load)
</script>

<style scoped>
.grid {
  display: grid; grid-template-columns: repeat(auto-fill, minmax(330px, 1fr)); gap: 16px;
}
.comp-card {
  background: var(--card); border: 1px solid var(--line); border-radius: var(--radius-lg);
  padding: 20px; box-shadow: var(--shadow-1); display: flex; flex-direction: column; gap: 12px;
}
.comp-top { display: flex; align-items: center; justify-content: space-between; }
.comp-badge {
  font-size: 12px; font-weight: 600; padding: 3px 11px; border-radius: 999px;
}
.comp-badge.open { background: var(--success-soft); color: var(--success); }
.comp-badge.closed { background: #eef1f0; color: var(--ink-3); }
.comp-badge.soon { background: var(--accent-soft); color: #a4650a; }
.comp-badge.offline { background: #f4f0ef; color: #9a6a5c; }
.comp-size { font-size: 12px; color: var(--ink-3); }
.comp-name { font-size: 17px; font-weight: 700; color: var(--ink); line-height: 1.4; }
.comp-desc {
  font-size: 13px; color: var(--ink-2); line-height: 1.75; min-height: 45px;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
}

.comp-timeline { display: flex; align-items: center; gap: 0; padding: 4px 0 2px; }
.tl-item { display: flex; align-items: center; gap: 7px; flex-shrink: 0; }
.tl-dot {
  width: 9px; height: 9px; border-radius: 50%; background: #d5ded9; flex-shrink: 0;
  transition: background 0.2s ease, box-shadow 0.2s ease;
}
.tl-dot.done { background: var(--brand-500); }
.tl-dot.active { background: var(--accent); box-shadow: 0 0 0 4px rgba(181, 154, 97, 0.18); }
.tl-text { display: flex; flex-direction: column; }
.tl-text b { font-size: 12px; color: var(--ink-2); font-weight: 500; }
.tl-text span { font-size: 12px; color: var(--ink); font-variant-numeric: tabular-nums; }
.tl-line { flex: 1; height: 2px; background: #e8eeec; margin: 0 12px; min-width: 24px; border-radius: 2px; }
.tl-line.done { background: var(--brand-400); }

.comp-foot {
  display: flex; align-items: center; justify-content: space-between; gap: 10px;
  padding-top: 12px; border-top: 1px dashed var(--line-soft); font-size: 12px;
}
.comp-ops { display: flex; align-items: center; gap: 6px; }

.comp-card.ended { opacity: 0.86; }
</style>
