<template>
  <div>
    <PageHeader title="项目中心" :subtitle="subtitle" icon="Files">
      <template #actions>
        <el-button plain @click="load">刷新</el-button>
        <el-button v-if="isStudent" type="primary" @click="createVisible = true"><el-icon><Plus /></el-icon>创建项目</el-button>
      </template>
    </PageHeader>

    <el-card class="page-card" shadow="never">
      <div class="filter-toolbar">
        <el-input v-model="query.keyword" placeholder="搜索项目名称" clearable class="filter-input"
          @keyup.enter="load" @clear="load">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-select v-model="query.status" placeholder="项目状态" clearable class="filter-select" @change="load">
          <el-option label="规划中" value="PLANNING" />
          <el-option label="进行中" value="IN_PROGRESS" />
          <el-option label="已完成" value="COMPLETED" />
        </el-select>
        <el-button type="primary" @click="load">搜索</el-button>
        <div class="toolbar-spacer" />
        <span class="result-count">共 <b>{{ total }}</b> 个项目</span>
      </div>
    </el-card>

    <div class="content-grid">
      <article v-for="p in list" :key="p.id" class="proj-card hoverable"
        role="link" tabindex="0"
        @click="$router.push(`/projects/${p.id}`)"
        @keyup.enter="$router.push(`/projects/${p.id}`)"
        @keyup.space.prevent="$router.push(`/projects/${p.id}`)">
        <div class="proj-head">
          <b class="proj-name">{{ p.name }}</b>
          <div class="proj-tags">
            <el-tooltip v-if="p.riskLevel && p.riskLevel !== 'LOW'" placement="top"
              :content="(p.riskReasons || []).join('；')">
              <el-tag size="small" effect="dark" :type="p.riskLevel === 'HIGH' ? 'danger' : 'warning'">
                {{ p.riskLevel === 'HIGH' ? '高风险' : '中风险' }}
              </el-tag>
            </el-tooltip>
            <el-tag :type="projType(p.status)" size="small" effect="light">{{ projLabel(p.status) }}</el-tag>
          </div>
        </div>
        <div class="proj-meta">
          <el-tag size="small" effect="plain" :type="p.type === 'COMPETITION' ? 'warning' : 'primary'">
            {{ p.type === 'COMPETITION' ? '竞赛项目' : '自定义项目' }}
          </el-tag>
          <span v-if="p.teamName" class="proj-team"><el-icon><OfficeBuilding /></el-icon>{{ p.teamName }}</span>
          <span v-if="p.competitionName" class="proj-team"><el-icon><Trophy /></el-icon>{{ p.competitionName }}</span>
        </div>
        <div class="proj-desc">{{ p.description || '暂无项目描述' }}</div>
        <div class="proj-foot">
          <span class="date"><el-icon><Calendar /></el-icon>{{ p.startDate || '?' }} ~ {{ p.endDate || '?' }}</span>
          <span class="go">查看详情 <el-icon><ArrowRight /></el-icon></span>
        </div>
      </article>
    </div>

    <EmptyState v-if="!list.length" title="暂无项目"
      description="还没有符合条件的项目,创建一个项目开始用里程碑和任务推进进度。" icon="Files">
      <template #action>
        <el-button v-if="isStudent" type="primary" @click="createVisible = true">创建项目</el-button>
      </template>
    </EmptyState>

    <div class="pagination-bar" v-if="total > query.pageSize">
      <el-pagination background layout="prev, pager, next" :total="total" :page-size="query.pageSize"
        :current-page="query.pageNum" @current-change="p => { query.pageNum = p; load() }" />
    </div>

    <el-dialog v-model="createVisible" title="创建项目" width="540px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="项目名称" prop="name"><el-input v-model="form.name" maxlength="200" /></el-form-item>
        <el-form-item label="项目类型" prop="type">
          <el-radio-group v-model="form.type">
            <el-radio value="COMPETITION">竞赛项目</el-radio>
            <el-radio value="CUSTOM">自定义项目</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="关联团队">
          <el-select v-model="form.teamId" clearable placeholder="可选,关联我的团队" style="width:100%">
            <el-option v-for="t in myTeams" :key="t.id" :label="t.name" :value="t.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="关联竞赛">
          <el-select v-model="form.competitionId" clearable filterable placeholder="竞赛项目需关联已上架竞赛" style="width:100%">
            <el-option v-for="c in competitions" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="起止日期">
          <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD"
            start-placeholder="开始日期" end-placeholder="结束日期" style="width:100%" />
        </el-form-item>
        <el-form-item label="项目描述"><el-input v-model="form.description" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" @click="onCreate">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getProjects, createProject, getMyCreatedTeams, getMyJoinedTeams, getCompetitions } from '../api'
import { useAuthStore } from '../store/auth'

const auth = useAuthStore()
const isStudent = computed(() => ['STUDENT', 'LEADER'].includes(auth.user?.role))
const subtitle = computed(() => {
  const role = auth.user?.role
  if (role === 'ADMIN') return '平台全部项目概览,可按状态与关键词检索'
  if (role === 'TEACHER') return '你指导团队的项目,按里程碑与任务推进进度'
  return '仅展示你所在团队与本人创建的项目,按里程碑与任务推进进度'
})

const list = ref([])
const total = ref(0)
const myTeams = ref([])
const competitions = ref([])
const createVisible = ref(false)
const formRef = ref()
const dateRange = ref([])
const query = reactive({ keyword: '', status: '', pageNum: 1, pageSize: 12 })
const form = reactive({ name: '', type: 'COMPETITION', teamId: null, competitionId: null, description: '' })
const rules = {
  name: [{ required: true, message: '请输入项目名称', trigger: 'blur' }],
}

const projLabel = s => ({ PLANNING: '规划中', IN_PROGRESS: '进行中', COMPLETED: '已完成' }[s] || s)
const projType = s => ({ PLANNING: 'info', IN_PROGRESS: 'primary', COMPLETED: 'success' }[s] || 'info')

// 空字符串参数会被后端当作过滤条件,发送前剔除
const clean = o => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== '' && v !== null && v !== undefined))

const load = async () => {
  const { data } = await getProjects(clean(query))
  list.value = data.list
  total.value = data.total
}

const onCreate = () => {
  formRef.value.validate(async valid => {
    if (!valid) return
    if (form.type === 'COMPETITION' && !form.competitionId) {
      return ElMessage.warning('竞赛项目需要关联一个已上架的竞赛')
    }
    try {
      await createProject({
        ...form,
        startDate: dateRange.value?.[0] || null,
        endDate: dateRange.value?.[1] || null,
      })
      ElMessage.success('创建成功')
      createVisible.value = false
      Object.assign(form, { name: '', teamId: null, competitionId: null, description: '' })
      dateRange.value = []
      load()
    } catch { /* 拦截器已提示 */ }
  })
}

onMounted(async () => {
  load()
  try {
    const [created, joined] = await Promise.all([getMyCreatedTeams(), getMyJoinedTeams().catch(() => ({ data: [] }))])
    myTeams.value = [...(created.data || []), ...(joined.data || [])]
  } catch { /* 忽略 */ }
  try {
    const { data } = await getCompetitions()
    competitions.value = (data || []).filter(c => c.status !== 'OFFLINE')
  } catch { /* 忽略 */ }
})
</script>

<style scoped>
.proj-card {
  cursor: pointer; border-radius: var(--radius-lg); position: relative; overflow: hidden;
  background: var(--card); border: 1px solid var(--line); box-shadow: var(--shadow-1);
  padding: 18px 20px 16px; transition: transform 0.2s ease, box-shadow 0.2s ease;
}
.proj-card::before {
  content: ''; position: absolute; top: 0; left: 0; right: 0; height: 3px;
  background: linear-gradient(90deg, var(--info), var(--brand-400), var(--accent));
}
.proj-card::after {
  content: ''; position: absolute; inset: 0; pointer-events: none;
  background: linear-gradient(115deg, transparent 25%, rgba(255, 255, 255, 0.58) 48%, transparent 70%);
  transform: translateX(-125%); transition: transform 0.65s var(--ease-out);
}
.proj-card:hover::after { transform: translateX(125%); }
.proj-card:hover { transform: translateY(-3px); box-shadow: var(--shadow-2); }
.proj-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 10px; }
.proj-tags { display: flex; align-items: center; gap: 6px; flex-shrink: 0; }
.proj-name { font-size: 16px; color: var(--ink); line-height: 1.4; }
.proj-meta { margin: 10px 0; display: flex; gap: 8px; align-items: center; flex-wrap: wrap; }
.proj-team { color: var(--ink-2); font-size: 12px; display: inline-flex; align-items: center; gap: 5px; }
.proj-desc {
  color: var(--ink-2); font-size: 13px; min-height: 40px; line-height: 1.6; overflow: hidden;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical;
}
.proj-foot {
  display: flex; justify-content: space-between; align-items: center;
  color: var(--ink-3); font-size: 12px; margin-top: 14px;
  padding-top: 12px; border-top: 1px dashed var(--line);
}
.proj-foot .date { display: inline-flex; align-items: center; gap: 5px; }
.proj-foot .go {
  color: var(--brand-600); font-weight: 600; display: inline-flex; align-items: center; gap: 3px;
  opacity: 0; transform: translateX(-4px); transition: opacity var(--motion-fast) ease, transform var(--motion-base) var(--ease-out);
}
.proj-card:hover .go { opacity: 1; transform: translateX(0); }
</style>
