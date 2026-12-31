<template>
  <div>
    <PageHeader title="指导教师工作台" subtitle="查看项目进展、给出评分与改进建议,反馈会实时推送给团队" icon="ChatLineSquare">
      <template #actions>
        <el-button plain @click="load">刷新</el-button>
      </template>
    </PageHeader>

    <div class="stats">
      <StatTile label="指导团队" :value="workload.guidedTeamCount || 0" icon="OfficeBuilding" tone="brand" />
      <StatTile label="指导项目" :value="workload.guidedProjectCount || 0" icon="FolderOpened" tone="green" />
      <StatTile label="我给出的反馈" :value="feedbacks.length" icon="ChatLineSquare" tone="brand" />
      <StatTile label="成果审核" :value="workload.reviewedAchievementCount || 0" icon="DocumentChecked" tone="amber" />
      <StatTile label="平均评分" :value="avgScore" unit="分" icon="Star" tone="amber" />
      <StatTile label="待关注项目" :value="pendingProjects.length" icon="Warning" tone="grey" />
    </div>

    <div class="fb-grid">
      <el-card class="page-card" shadow="never">
        <template #header>
          <div class="card-head">
            <div class="card-title">反馈记录</div>
            <span class="dim">共 {{ feedbacks.length }} 条</span>
          </div>
        </template>

        <div class="fb-list" v-loading="loading">
          <article v-for="f in feedbacks" :key="f.id" class="fb">
            <div class="fb-head">
              <div class="fb-title">
                <span class="fb-project">{{ f.projectName }}</span>
                <el-tag size="small" effect="plain" type="info">{{ f.teamName || '未关联团队' }}</el-tag>
              </div>
              <div class="fb-score">
                <el-rate :model-value="f.score" disabled size="small" />
                <span class="score-num">{{ f.score }}.0</span>
              </div>
            </div>
            <p class="fb-content">{{ f.content }}</p>
            <div class="fb-suggest" v-if="f.suggestion">
              <el-icon><Opportunity /></el-icon>
              <span>{{ f.suggestion }}</span>
            </div>
            <div class="fb-foot">
              <span class="dim">{{ fmt(f.createTime) }} · {{ f.teacherName }}</span>
              <div>
                <el-button link type="primary" @click="goProject(f)">查看项目</el-button>
                <el-button link type="danger" @click="remove(f)">删除</el-button>
              </div>
            </div>
          </article>

          <EmptyState v-if="!loading && !feedbacks.length" title="还没有给出反馈"
            description="在项目详情页可以针对具体项目给出评分、评价与改进建议,团队会实时收到通知。"
            icon="ChatLineSquare" />
        </div>
      </el-card>

      <el-card class="page-card" shadow="never">
        <template #header>
          <div class="card-head">
            <div class="card-title">可反馈的项目</div>
            <span class="dim">{{ pendingProjects.length }} 个</span>
          </div>
        </template>
        <div class="pp-list" v-loading="loadingProjects">
          <div v-for="p in pendingProjects" :key="p.id" class="pp hoverable"
            role="link" tabindex="0"
            @click="goProject(p)" @keyup.enter="goProject(p)" @keyup.space.prevent="goProject(p)">
            <div class="pp-name">{{ p.name }}</div>
            <div class="pp-meta">
              <el-tag size="small" effect="plain">{{ projectStatus(p.status) }}</el-tag>
              <span class="dim">{{ p.progress }}%</span>
            </div>
            <el-progress :percentage="p.progress" :stroke-width="5" :show-text="false" />
          </div>
          <EmptyState v-if="!loadingProjects && !pendingProjects.length" title="暂无项目"
            description="还没有可指导的项目。" icon="FolderOpened" />
        </div>
      </el-card>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '../components/PageHeader.vue'
import StatTile from '../components/StatTile.vue'
import EmptyState from '../components/EmptyState.vue'
import { getMyFeedbacks, getProjects, deleteFeedback, getTeacherWorkload } from '../api'

const router = useRouter()
const feedbacks = ref([])
const projects = ref([])
const loading = ref(false)
const loadingProjects = ref(false)
const workload = ref({
  guidedTeamCount: 0, guidedProjectCount: 0, feedbackCount: 0, reviewedAchievementCount: 0,
})

const fmt = v => (v ? String(v).replace('T', ' ').slice(0, 16) : '')
const projectStatus = s => ({ PLANNING: '规划中', IN_PROGRESS: '进行中', COMPLETED: '已完成', PAUSED: '已暂停' }[s] || s)

const avgScore = computed(() => {
  if (!feedbacks.value.length) return '0.0'
  const sum = feedbacks.value.reduce((a, b) => a + (b.score || 0), 0)
  return (sum / feedbacks.value.length).toFixed(1)
})
const pendingProjects = computed(() => projects.value.filter(p => p.status !== 'COMPLETED'))

const load = async () => {
  loading.value = true
  try {
    const { data } = await getMyFeedbacks()
    feedbacks.value = data || []
  } catch { /* 拦截器已提示 */ } finally {
    loading.value = false
  }
}

const loadProjects = async () => {
  loadingProjects.value = true
  try {
    const { data } = await getProjects({ pageNum: 1, pageSize: 50 })
    projects.value = data.list || []
  } catch { /* 忽略 */ } finally {
    loadingProjects.value = false
  }
}

const loadWorkload = async () => {
  try {
    const { data } = await getTeacherWorkload()
    workload.value = data || workload.value
  } catch { /* 忽略 */ }
}

const goProject = item => router.push(`/projects/${item.projectId || item.id}`)

const remove = async f => {
  try {
    await ElMessageBox.confirm('确定删除这条反馈吗?', '删除确认', { type: 'warning' })
  } catch { return }
  try {
    await deleteFeedback(f.id)
    ElMessage.success('反馈已删除')
    load()
  } catch { /* 拦截器已提示 */ }
}

onMounted(() => {
  load()
  loadProjects()
  loadWorkload()
})
</script>

<style scoped>
.stats { display: grid; grid-template-columns: repeat(6, 1fr); gap: 12px; margin-bottom: 16px; }
.fb-grid {
  display: grid; grid-template-columns: minmax(0, 1.6fr) minmax(0, 1fr);
  gap: 16px; align-items: start;
}
.fb-list { min-height: 140px; }
.fb { padding: 14px 0; border-bottom: 1px solid var(--line-soft); }
.fb:last-child { border-bottom: none; }
.fb-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.fb-title { display: flex; align-items: center; gap: 8px; min-width: 0; }
.fb-project { font-size: 14.5px; font-weight: 600; color: var(--ink); }
.fb-score { display: flex; align-items: center; gap: 6px; flex-shrink: 0; }
.score-num { font-size: 13px; font-weight: 700; color: var(--accent); }
.fb-content { margin-top: 8px; font-size: 13px; color: var(--ink-2); line-height: 1.75; }
.fb-suggest {
  margin-top: 10px; display: flex; gap: 7px; align-items: flex-start;
  padding: 9px 12px; border-radius: var(--radius-sm);
  background: var(--accent-soft); color: #8a5a09; font-size: 12.5px; line-height: 1.7;
}
.fb-foot { display: flex; align-items: center; justify-content: space-between; margin-top: 10px; font-size: 12px; }

.pp-list { display: flex; flex-direction: column; gap: 10px; min-height: 120px; }
.pp { padding: 12px 14px; border: 1px solid var(--line); border-radius: var(--radius); cursor: pointer; }
.pp-name { font-size: 13.5px; font-weight: 600; color: var(--ink); }
.pp-meta { display: flex; align-items: center; justify-content: space-between; margin: 8px 0 6px; font-size: 12px; }

@media (max-width: 1100px) {
  .fb-grid { grid-template-columns: 1fr; }
  .stats { grid-template-columns: repeat(3, 1fr); }
}
@media (max-width: 900px) {
  .stats { grid-template-columns: repeat(2, 1fr); }
}
</style>
