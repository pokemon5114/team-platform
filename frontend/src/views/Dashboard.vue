<template>
  <div>
    <section class="greet">
      <div class="greet-main">
        <p class="greet-eyebrow">{{ roleHint }} · {{ todayLine }}</p>
        <h2>{{ greeting }},{{ auth.user?.realName }}</h2>
        <p class="greet-sub">{{ greetTip }}</p>
        <div class="greet-ops">
          <el-button type="primary" size="small" @click="$router.push('/teams')">找团队</el-button>
          <el-button size="small" plain @click="$router.push('/recruitments')">看招募</el-button>
          <el-button size="small" plain @click="$router.push('/achievements')">成果中心</el-button>
          <el-button size="small" plain @click="$router.push('/competitions')">竞赛中心</el-button>
          <el-button v-if="isAdmin" size="small" plain @click="$router.push('/admin?tab=dashboard')">数据看板</el-button>
        </div>
      </div>
      <div class="greet-deco" aria-hidden="true">
        <span class="deco-ring r1" /><span class="deco-ring r2" /><span class="deco-dot d1" />
        <span class="deco-dot d2 amber" /><span class="deco-dot d3" />
      </div>
    </section>

    <!-- ============ 教师视角 ============ -->
    <template v-if="isTeacher">
      <div class="stats">
        <button v-for="s in teacherStats" :key="s.label" type="button" class="stat"
          @click="s.to && $router.push(s.to)">
          <span class="stat-num">{{ s.value }}</span>
          <span class="stat-label">{{ s.label }}</span>
        </button>
      </div>

      <el-alert v-if="highRiskProjects.length" class="risk-banner" type="error" :closable="false" show-icon
        :title="`${highRiskProjects.length} 个项目存在高风险,建议优先跟进`">
        <div class="risk-links">
          <span v-for="p in highRiskProjects" :key="p.id" class="risk-link"
            @click="$router.push(`/projects/${p.id}`)">
            {{ p.name }}
          </span>
        </div>
      </el-alert>

      <el-row :gutter="16">
        <el-col :span="16">
          <el-card class="page-card">
            <template #header><div class="card-head"><span>我指导的项目</span></div></template>
            <el-empty v-if="!myGuidedProjects.length" description="暂无指导项目,可在「项目管理」中创建" :image-size="80" />
            <div v-for="g in myGuidedProjects" :key="g.project.id" class="guide-row"
              @click="$router.push(`/projects/${g.project.id}`)">
              <div class="guide-main">
                <div class="guide-title">
                  <b>{{ g.project.name }}</b>
                  <el-tag v-if="g.project.riskLevel === 'HIGH'" size="small" type="danger" effect="light">高风险</el-tag>
                  <el-tag v-else-if="g.project.riskLevel === 'MEDIUM'" size="small" type="warning" effect="light">中风险</el-tag>
                </div>
                <div class="guide-sub">{{ g.project.teamName || '个人项目' }} · {{ g.project.startDate || '?' }} ~ {{ g.project.endDate || '?' }}</div>
                <el-progress :percentage="g.msProgress" :stroke-width="8"
                  :color="g.msProgress === 100 ? '#4f795d' : '#506f5b'" />
              </div>
              <div class="guide-side">
                <span>里程碑 {{ g.msDone }}/{{ g.msTotal }}</span>
                <span>任务 {{ g.taskDone }}/{{ g.taskTotal }}</span>
              </div>
            </div>
          </el-card>

          <el-card class="page-card">
            <template #header>
              <div class="card-head">
                <span>学生团队进展</span>
                <el-button link type="primary" @click="$router.push('/teams')">全部团队</el-button>
              </div>
            </template>
            <el-empty v-if="!teamProgress.length" description="暂无学生团队" :image-size="80" />
            <div v-for="t in teamProgress" :key="t.id" class="todo-row">
              <div class="team-line">
                <b>{{ t.name }}</b>
                <span class="team-line-sub">{{ t.leaderName }} · {{ t.currentSize }}/{{ t.maxSize }} 人 · {{ statusLabel(t.status) }}</span>
              </div>
              <el-tag size="small" effect="light" :type="statusType(t.status)">{{ t.projectCount }} 个项目</el-tag>
            </div>
          </el-card>
        </el-col>

        <el-col :span="8">
          <el-card class="page-card">
            <template #header>
              <div class="card-head">
                <span>待审核成果</span>
                <el-button link type="primary" @click="$router.push('/achievements')">全部成果</el-button>
              </div>
            </template>
            <el-empty v-if="!pendingAchievements.length" description="绑定团队的成果均已处理" :image-size="80" />
            <div v-for="a in pendingAchievements" :key="a.id" class="todo-row audit-row"
              @click="$router.push('/achievements')">
              <div class="team-line">
                <b>{{ a.name }}</b>
                <span class="team-line-sub">{{ a.uploaderName }} · {{ a.teamName || a.projectName || '未关联团队' }}</span>
              </div>
              <el-tag size="small" type="warning" effect="light">待审核</el-tag>
            </div>
          </el-card>
        </el-col>
      </el-row>
    </template>

    <!-- ============ 管理员视角 ============ -->
    <template v-else-if="isAdmin">
      <div class="stats">
        <button v-for="s in adminStats" :key="s.label" type="button" class="stat"
          @click="s.to && $router.push(s.to)">
          <span class="stat-num">{{ s.value }}</span>
          <span class="stat-label">{{ s.label }}</span>
        </button>
      </div>

      <el-row :gutter="16">
        <el-col :span="12">
          <el-card class="page-card">
            <template #header><div class="card-head"><span>平台团队</span></div></template>
            <el-table :data="adminTeams" size="default">
              <el-table-column prop="name" label="团队" min-width="140" />
              <el-table-column prop="leaderName" label="负责人" width="90" />
              <el-table-column label="人数" width="70">
                <template #default="{ row }">{{ row.currentSize }}/{{ row.maxSize }}</template>
              </el-table-column>
              <el-table-column label="状态" width="90">
                <template #default="{ row }">
                  <el-tag size="small" effect="light" :type="statusType(row.status)">{{ statusLabel(row.status) }}</el-tag>
                </template>
              </el-table-column>
            </el-table>
          </el-card>
        </el-col>
        <el-col :span="12">
          <el-card class="page-card">
            <template #header><div class="card-head"><span>平台项目</span></div></template>
            <el-table :data="adminProjects" size="default">
              <el-table-column prop="name" label="项目" min-width="160" />
              <el-table-column prop="teamName" label="团队" min-width="110" />
              <el-table-column label="风险" width="90">
                <template #default="{ row }">
                  <el-tag v-if="row.riskLevel === 'HIGH'" size="small" type="danger" effect="light">高风险</el-tag>
                  <el-tag v-else-if="row.riskLevel === 'MEDIUM'" size="small" type="warning" effect="light">中风险</el-tag>
                  <span v-else class="dim">正常</span>
                </template>
              </el-table-column>
              <el-table-column label="状态" width="90">
                <template #default="{ row }">
                  <el-tag size="small" effect="light" :type="projType(row.status)">{{ projLabel(row.status) }}</el-tag>
                </template>
              </el-table-column>
            </el-table>
          </el-card>
        </el-col>
      </el-row>
    </template>

    <!-- ============ 学生 / 负责人视角 ============ -->
    <template v-else>
      <div class="stats">
        <button v-for="s in stats" :key="s.label" type="button" class="stat" @click="s.to && $router.push(s.to)">
          <span class="stat-num">{{ s.value }}</span>
          <span class="stat-label">{{ s.label }}</span>
        </button>
      </div>

      <el-row :gutter="16">
        <el-col :span="16">
          <el-card class="page-card">
            <template #header>
              <div class="card-head">
                <span>我的团队</span>
                <el-button type="primary" size="small" @click="$router.push('/teams')">去组队</el-button>
              </div>
            </template>
            <el-empty v-if="!joined.length" description="还没有加入任何团队,去招募大厅看看吧" :image-size="80" />
            <el-table v-else :data="joined">
              <el-table-column prop="name" label="团队" min-width="140" />
              <el-table-column prop="leaderName" label="负责人" width="100" />
              <el-table-column label="人数" width="80">
                <template #default="{ row }">{{ row.currentSize }}/{{ row.maxSize }}</template>
              </el-table-column>
              <el-table-column label="状态" width="100">
                <template #default="{ row }">
                  <el-tag :type="statusType(row.status)" size="small" effect="light">{{ statusLabel(row.status) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column width="90">
                <template #default="{ row }">
                  <el-button link type="primary" @click="$router.push(`/teams/${row.id}`)">详情</el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-card>

          <el-card class="page-card">
            <template #header><div class="card-head"><span>待处理事务</span></div></template>
            <el-empty v-if="!leaderTeams.length" description="创建团队后,可以在这里审核申请、管理邀请" :image-size="80" />
            <template v-else>
              <div v-for="t in leaderTeams" :key="t.id" class="todo-row">
                <span>「{{ t.name }}」收到的申请</span>
                <el-badge :value="pendingCounts[t.id] || 0" :hidden="!(pendingCounts[t.id] > 0)">
                  <el-button size="small" type="primary" plain @click="$router.push(`/teams/${t.id}`)">去处理</el-button>
                </el-badge>
              </div>
            </template>
          </el-card>
        </el-col>

        <el-col :span="8">
          <el-card class="page-card">
            <template #header>
              <div class="card-head">
                <span>为我推荐</span>
                <el-button link type="primary" @click="$router.push('/recruitments')">更多</el-button>
              </div>
            </template>
            <el-empty v-if="!recommendations.length" description="完善技能标签后,可获取岗位推荐" :image-size="80" />
            <div v-for="r in recommendations" :key="r.recruitment.id" class="rec-row"
              @click="$router.push('/recruitments')">
              <div class="rec-score" :class="{ hot: r.score >= 80 }">{{ r.score }}</div>
              <div class="rec-body">
                <div class="rec-name">{{ r.recruitment.positionName }}</div>
                <div class="rec-team">{{ r.recruitment.teamName }}</div>
                <div class="rec-tags">
                  <span v-for="t in r.matchedTags" :key="t" class="chip">{{ t }}</span>
                </div>
              </div>
            </div>
          </el-card>

          <el-card class="page-card">
            <template #header><div class="card-head"><span>快捷入口</span></div></template>
            <div class="quick">
              <button class="quick-item" @click="$router.push('/teams')"><el-icon><Plus /></el-icon>创建团队</button>
              <button class="quick-item" @click="$router.push('/projects')"><el-icon><Notebook /></el-icon>创建项目</button>
              <button class="quick-item" @click="$router.push('/profile')"><el-icon><User /></el-icon>完善档案</button>
              <button class="quick-item" @click="$router.push('/recruitments')"><el-icon><Opportunity /></el-icon>寻找团队</button>
              <button class="quick-item" @click="$router.push('/achievements')"><el-icon><Files /></el-icon>成果中心</button>
              <button class="quick-item" @click="$router.push('/competitions')"><el-icon><Trophy /></el-icon>竞赛中心</button>
            </div>
          </el-card>
        </el-col>
      </el-row>
    </template>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useAuthStore } from '../store/auth'
import {
  getMyJoinedTeams, getMyCreatedTeams, getTeamApplications, getRecommendations,
  getMyInvitations, getProjects, getTeams, getRecruitments,
  getProjectDetail, getMyGuidedTeams, getAchievements, getMyTasks, getTeacherWorkload,
  getAdminDashboard, getMyPendingApplicationCount,
} from '../api'
import { Plus, Notebook, User, Opportunity, Files, Trophy } from '@element-plus/icons-vue'

const auth = useAuthStore()
const joined = ref([])
const leaderTeams = ref([])
const pendingCounts = ref({})
const recommendations = ref([])
const pendingTotal = ref(0)
const invTotal = ref(0)
const myTasks = ref([])

// 教师 / 管理员视角数据
const myGuidedProjects = ref([])
const teamProgress = ref([])
const pendingAchievements = ref([])
const adminTeams = ref([])
const adminProjects = ref([])
const openRecruitTotal = ref(0)
const teacherWorkload = ref({ guidedTeamCount: 0, guidedProjectCount: 0, feedbackCount: 0, reviewedAchievementCount: 0 })
const adminOverview = ref({})

const isTeacher = computed(() => auth.user?.role === 'TEACHER')
const isAdmin = computed(() => auth.user?.role === 'ADMIN')

const roleHint = computed(() => {
  const map = { TEACHER: '指导教师视角', ADMIN: '管理员视角', LEADER: '团队负责人', STUDENT: '学生' }
  return map[auth.user?.role] || '学生'
})

const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 6) return '夜深了'
  if (h < 12) return '早上好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})

const todayLine = computed(() => {
  const d = new Date()
  const week = ['日', '一', '二', '三', '四', '五', '六'][d.getDay()]
  return `${d.getMonth() + 1}月${d.getDate()}日 星期${week}`
})

const greetTip = computed(() => {
  const map = {
    TEACHER: '去「教师工作台」看看项目进展,并给团队一条反馈。',
    ADMIN: '去「管理后台」处理举报、维护竞赛与技能标签库。',
    LEADER: '你负责的团队正在等你处理新的申请与邀请。',
    STUDENT: '完善技能标签,平台会为你推荐更合适的团队与岗位。',
  }
  return map[auth.user?.role] || '完善技能标签,平台会为你推荐更合适的团队与岗位。'
})

const stats = computed(() => [
  { label: '加入的团队', value: joined.value.length, to: '/my-teams' },
  { label: '我创建的团队', value: leaderTeams.value.length, to: '/my-teams?scope=created' },
  { label: '我的待办', value: myTasks.value.filter(t => t.status !== 'DONE').length, to: '/my-tasks' },
  { label: '逾期任务', value: myTasks.value.filter(t => t.overdue).length, to: '/my-tasks' },
  { label: '我的待处理申请', value: pendingTotal.value, to: '/my-applications' },
  { label: '收到的邀请', value: invTotal.value, to: '/my-applications' },
])

const teacherStats = computed(() => [
  { label: '指导团队', value: teacherWorkload.value.guidedTeamCount, to: '/teams' },
  { label: '指导项目', value: teacherWorkload.value.guidedProjectCount, to: '/projects' },
  { label: '已给反馈', value: teacherWorkload.value.feedbackCount, to: '/feedbacks' },
  { label: '成果审核', value: teacherWorkload.value.reviewedAchievementCount, to: '/achievements' },
  { label: '待审核成果', value: pendingAchievements.value.length, to: '/achievements' },
  { label: '开放招募岗位', value: openRecruitTotal.value, to: '/recruitments' },
])

const adminStats = computed(() => [
  { label: '注册用户', value: adminOverview.value.userCount || 0, to: '/admin' },
  { label: '平台团队', value: adminOverview.value.teamCount || 0, to: '/teams' },
  { label: '平台项目', value: adminOverview.value.projectCount || 0, to: '/projects' },
  { label: '成果归档', value: adminOverview.value.achievementCount || 0, to: '/achievements' },
  { label: '竞赛总数', value: adminOverview.value.competitionCount || 0, to: '/competitions' },
  { label: '申请总数', value: adminOverview.value.applicationCount || 0, to: '/admin' },
])

const highRiskProjects = computed(() =>
  myGuidedProjects.value.filter(g => g.project.riskLevel === 'HIGH').map(g => g.project)
)

const statusLabel = s => ({ RECRUITING: '招募中', FULL: '已满员', CLOSED: '已关闭' }[s] || s)
const statusType = s => ({ RECRUITING: 'success', FULL: 'warning', CLOSED: 'info' }[s] || 'info')
const projLabel = s => ({ PLANNING: '规划中', IN_PROGRESS: '进行中', COMPLETED: '已完成' }[s] || s)
const projType = s => ({ PLANNING: 'info', IN_PROGRESS: 'primary', COMPLETED: 'success' }[s] || 'info')
const prioLabel = p => ({ 1: '高', 2: '中', 3: '低' }[p] || '中')
const prioType = p => ({ 1: 'danger', 2: 'warning', 3: 'info' }[p] || 'info')

/** 学生/负责人数据 */
const loadStudentView = async () => {
  const [joinedRes, createdRes, recRes, invRes, taskRes, pendingRes] = await Promise.all([
    getMyJoinedTeams(),
    getMyCreatedTeams(),
    getRecommendations().catch(() => ({ data: [] })),
    getMyInvitations({ pageNum: 1, pageSize: 1 }),
    getMyTasks().catch(() => ({ data: [] })),
    getMyPendingApplicationCount().catch(() => ({ data: 0 })),
  ])
  joined.value = joinedRes.data || []
  leaderTeams.value = createdRes.data || []
  recommendations.value = (recRes.data || []).slice(0, 4)
  pendingTotal.value = pendingRes.data || 0
  invTotal.value = invRes.data.total
  myTasks.value = taskRes.data || []
  for (const t of leaderTeams.value) {
    try {
      const { data } = await getTeamApplications(t.id, { pageNum: 1, pageSize: 1 })
      pendingCounts.value[t.id] = data.total
    } catch { /* 非负责人 */ }
  }
}

/** 教师数据:后端仅返回所绑定团队的项目与成果 */
const loadTeacherView = async () => {
  const [projRes, guideRes, achRes, workloadRes] = await Promise.all([
    getProjects({ pageNum: 1, pageSize: 100 }),
    getMyGuidedTeams(),
    getAchievements({ status: 'PENDING', pageNum: 1, pageSize: 6 }).catch(() => ({ data: { list: [] } })),
    getTeacherWorkload().catch(() => ({ data: null })),
  ])
  if (workloadRes.data) teacherWorkload.value = workloadRes.data
  const all = projRes.data.list || []
  pendingAchievements.value = achRes.data.list || []
  const teams = guideRes.data || []

  const details = await Promise.all(all.map(p => getProjectDetail(p.id).catch(() => null)))
  const enriched = all.map((p, i) => {
    const d = details[i]
    if (!d) return null
    const ms = d.data.milestones || []
    const tasks = d.data.tasks || []
    return {
      project: p,
      msTotal: ms.length,
      msDone: ms.filter(m => m.status === 'COMPLETED').length,
      msProgress: ms.length ? Math.round(ms.filter(m => m.status === 'COMPLETED').length * 100 / ms.length) : 0,
      taskTotal: tasks.length,
      taskDone: tasks.filter(t => t.status === 'DONE').length,
      tasks,
    }
  }).filter(Boolean)
  myGuidedProjects.value = enriched

  const countByTeam = {}
  all.forEach(p => { if (p.teamId) countByTeam[p.teamId] = (countByTeam[p.teamId] || 0) + 1 })
  teamProgress.value = teams.map(t => ({ ...t, projectCount: countByTeam[t.id] || 0 }))

  try {
    openRecruitTotal.value = (await getRecruitments({ status: 'OPEN', pageNum: 1, pageSize: 1 })).data.total
  } catch { openRecruitTotal.value = 0 }
}

/** 管理员数据:平台概览 */
const loadAdminView = async () => {
  const [teamRes, projRes, dashRes] = await Promise.all([
    getTeams({ pageNum: 1, pageSize: 50 }),
    getProjects({ pageNum: 1, pageSize: 50 }),
    getAdminDashboard().catch(() => ({ data: null })),
  ])
  adminTeams.value = teamRes.data.list || []
  adminProjects.value = projRes.data.list || []
  adminOverview.value = dashRes.data?.overview || {}
  try {
    openRecruitTotal.value = (await getRecruitments({ status: 'OPEN', pageNum: 1, pageSize: 1 })).data.total
  } catch { openRecruitTotal.value = 0 }
}

onMounted(async () => {
  try {
    if (isTeacher.value) {
      await loadTeacherView()
    } else if (isAdmin.value) {
      await loadAdminView()
    } else {
      await loadStudentView()
    }
  } catch { /* 拦截器已提示 */ }
})
</script>

<style scoped>
.greet {
  position: relative; overflow: hidden; margin-bottom: 16px;
  padding: 26px 30px; border-radius: var(--radius-lg);
  background:
    radial-gradient(circle at 88% 12%, rgba(181, 154, 97, 0.23), transparent 14rem),
    radial-gradient(circle at 72% 120%, rgba(120, 133, 141, 0.18), transparent 18rem),
    linear-gradient(120deg, var(--brand-900) 0%, var(--brand-700) 62%, var(--brand-600) 100%);
  box-shadow: 0 14px 34px rgba(10, 63, 57, 0.24);
}
.greet-main { position: relative; z-index: 1; }
.greet-eyebrow {
  font-size: 12px; letter-spacing: 1px; color: rgba(255, 255, 255, 0.55);
  text-transform: uppercase;
}
.greet h2 { font-size: 26px; font-weight: 700; color: #fff; margin-top: 6px; letter-spacing: 0.5px; }
.greet-sub { margin-top: 8px; font-size: 13.5px; color: rgba(255, 255, 255, 0.72); max-width: 46em; }
.greet-ops { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 18px; }
.greet-ops .el-button--primary { background: #fff; border-color: #fff; color: var(--brand-700); box-shadow: none; }
.greet-ops .el-button--primary:hover { background: var(--accent); border-color: var(--accent); color: var(--brand-900); }
.greet-ops .el-button.is-plain {
  background: rgba(255, 255, 255, 0.1); border-color: rgba(255, 255, 255, 0.28); color: #fff;
}
.greet-ops .el-button.is-plain:hover { background: rgba(255, 255, 255, 0.2); border-color: rgba(255, 255, 255, 0.5); color: #fff; }

.greet-deco { position: absolute; inset: 0; pointer-events: none; }
.deco-ring {
  position: absolute; border-radius: 50%; border: 1px solid rgba(255, 255, 255, 0.12);
}
.deco-ring.r1 { width: 260px; height: 260px; right: -60px; top: -90px; }
.deco-ring.r2 { width: 170px; height: 170px; right: 120px; bottom: -80px; }
.deco-dot { position: absolute; border-radius: 50%; background: rgba(255, 255, 255, 0.55); }
.deco-dot.d1 { width: 10px; height: 10px; right: 88px; top: 46px; }
.deco-dot.d2 { width: 7px; height: 7px; right: 210px; top: 92px; }
.deco-dot.d3 { width: 5px; height: 5px; right: 36px; bottom: 54px; }
.deco-dot.amber { background: var(--accent); }
.deco-ring.r1 { animation: orbitDrift 8s ease-in-out infinite alternate; }
.deco-ring.r2 { animation: orbitDrift 10s ease-in-out -2s infinite alternate-reverse; }
.deco-dot { animation: dotFloat 3.8s ease-in-out infinite alternate; }
.deco-dot.d2 { animation-delay: -1.2s; }
.deco-dot.d3 { animation-delay: -2s; }
@keyframes orbitDrift { to { transform: translate(-8px, 8px) scale(1.04); } }
@keyframes dotFloat { to { transform: translateY(-7px) scale(1.12); } }

.stats { display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 12px; margin-bottom: 16px; }
.stat {
  --stat-accent: var(--brand-500);
  position: relative; overflow: hidden;
  background: var(--card); border: 1px solid var(--line); border-radius: var(--radius);
  padding: 16px 18px 14px; display: flex; flex-direction: column; gap: 2px;
  cursor: pointer; text-align: left; font: inherit;
  transition: transform var(--motion-base) var(--ease-out), box-shadow var(--motion-base) ease,
    border-color var(--motion-base) ease, background var(--motion-base) ease;
}
.stat::before {
  content: ''; position: absolute; left: 0; top: 12px; bottom: 12px; width: 3px; border-radius: 0 9px 9px 0;
  background: var(--stat-accent); transform: scaleY(0.35); opacity: 0;
  transition: transform var(--motion-base) var(--ease-out), opacity var(--motion-fast) ease;
}
.stat:nth-child(2) { --stat-accent: var(--info); }
.stat:nth-child(3) { --stat-accent: var(--accent); }
.stat:nth-child(4) { --stat-accent: var(--clay); }
.stat:hover {
  transform: translateY(-3px); box-shadow: var(--shadow-color); border-color: var(--brand-100);
  background: linear-gradient(135deg, #fff 72%, color-mix(in srgb, var(--stat-accent) 7%, #fff));
}
.stat:hover::before { transform: scaleY(1); opacity: 1; }
.stat:active { transform: translateY(-1px) scale(0.99); }
.stat-num { font-size: 28px; font-weight: 700; color: var(--ink); font-variant-numeric: tabular-nums; line-height: 1.1; }
.stat-label { font-size: 12px; color: var(--ink-2); }

.card-head { display: flex; justify-content: space-between; align-items: center; }
.risk-banner { margin-bottom: 16px; border-radius: var(--radius-sm); }
.risk-links { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 4px; }
.risk-link {
  padding: 2px 10px; border-radius: 999px; font-size: 12px; cursor: pointer;
  background: #fdf2f2; border: 1px solid #f1cfcd; color: #b4453f;
  transition: background var(--motion-fast) ease, transform var(--motion-fast) var(--ease-out);
}
.risk-link:hover { background: #fbe6e4; transform: translateY(-1px); }
.guide-title { display: flex; align-items: center; gap: 8px; }
.todo-row {
  display: flex; justify-content: space-between; align-items: center;
  padding: 11px 4px; border-bottom: 1px dashed #e8eeec; font-size: 14px; color: var(--ink);
}
.todo-row:last-child { border-bottom: none; }
.team-line { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
.team-line b { font-size: 14px; }
.team-line-sub { color: var(--ink-2); font-size: 12px; }

.guide-row {
  display: flex; justify-content: space-between; align-items: center; gap: 20px;
  padding: 13px 4px; border-bottom: 1px dashed #e8eeec; cursor: pointer;
}
.guide-row, .audit-row, .rec-row { transition: background var(--motion-fast) ease, transform var(--motion-fast) var(--ease-out); }
.guide-row:hover { background: linear-gradient(90deg, var(--brand-50), transparent); transform: translateX(3px); }
.guide-row:last-child { border-bottom: none; }
.guide-main { flex: 1; min-width: 0; }
.guide-main b { font-size: 14px; color: var(--ink); }
.guide-sub { color: var(--ink-2); font-size: 12px; margin: 4px 0 8px; }
.guide-side { display: flex; flex-direction: column; gap: 4px; color: var(--ink-2); font-size: 12px; text-align: right; flex-shrink: 0; }
.audit-row { cursor: pointer; }
.audit-row:hover { background: linear-gradient(90deg, var(--clay-soft), transparent); transform: translateX(3px); }

.rec-row { display: flex; gap: 12px; align-items: flex-start; padding: 11px 4px; border-bottom: 1px dashed #e8eeec; cursor: pointer; }
.rec-row:hover { background: linear-gradient(90deg, var(--brand-50), var(--accent-soft)); transform: translateX(3px); }
.rec-row:last-child { border-bottom: none; }
.rec-score {
  width: 40px; height: 40px; border-radius: 10px; flex-shrink: 0;
  background: var(--brand-50); color: var(--brand-700);
  display: flex; align-items: center; justify-content: center;
  font-size: 15px; font-weight: 700; font-variant-numeric: tabular-nums;
}
.rec-score.hot { background: var(--accent-soft); color: var(--accent-strong); }
.rec-body { flex: 1; min-width: 0; }
.rec-name { font-size: 14px; font-weight: 600; color: var(--ink); }
.rec-team { font-size: 12px; color: var(--ink-2); margin: 3px 0 6px; }
.rec-tags { display: flex; gap: 6px; flex-wrap: wrap; }
.chip {
  display: inline-flex; padding: 1px 9px; border-radius: 999px;
  background: var(--brand-50); color: var(--brand-700); font-size: 12px;
}

.quick { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
.quick-item {
  --quick-accent: var(--brand-500);
  display: flex; align-items: center; justify-content: center; gap: 7px;
  height: 64px; border-radius: var(--radius-sm); border: 1px solid var(--line);
  background: #fff; color: var(--ink); font-size: 13px; cursor: pointer;
  transition: transform var(--motion-fast) var(--ease-out), box-shadow var(--motion-fast) ease,
    border-color var(--motion-fast) ease, color var(--motion-fast) ease, background var(--motion-fast) ease;
}
.quick-item:nth-child(2), .quick-item:nth-child(5) { --quick-accent: var(--info); }
.quick-item:nth-child(3), .quick-item:nth-child(6) { --quick-accent: var(--accent-strong); }
.quick-item:hover {
  transform: translateY(-2px); border-color: color-mix(in srgb, var(--quick-accent) 55%, var(--line));
  color: var(--quick-accent); background: color-mix(in srgb, var(--quick-accent) 7%, #fff);
  box-shadow: 0 7px 16px color-mix(in srgb, var(--quick-accent) 14%, transparent);
}
.quick-item:hover .el-icon { transform: rotate(-6deg) scale(1.12); }
.quick-item .el-icon { transition: transform var(--motion-base) var(--ease-spring); }
.quick-item:active { transform: translateY(0) scale(0.98); }
</style>
