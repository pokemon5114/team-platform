<template>
  <div>
    <PageHeader :title="isStudent ? '我的申请' : '我的邀请'"
      :subtitle="isStudent ? '查看你发出的申请与收到的邀请,实时掌握审核进度' : '学生团队邀请你担任指导教师后,会在这里等待你确认'"
      icon="Bell">
      <template #actions>
        <el-button plain @click="load">刷新</el-button>
      </template>
    </PageHeader>

    <el-card v-if="isStudent" class="page-card" shadow="never">
      <el-tabs v-model="tab" @tab-change="load">
        <el-tab-pane label="我的申请" name="applications" />
        <el-tab-pane label="我的邀请" name="invitations" />
      </el-tabs>
    </el-card>

    <el-card v-if="isStudent && tab === 'applications'" class="page-card" shadow="never">
      <el-table v-if="list.length" :data="list" class="nice-table">
        <el-table-column prop="teamName" label="团队" min-width="140" />
        <el-table-column prop="positionName" label="岗位" min-width="120" />
        <el-table-column prop="selfIntro" label="申请说明" min-width="200" show-overflow-tooltip />
        <el-table-column label="综合分" width="150">
          <template #default="{ row }">
            <b class="composite-score">{{ row.compositeScore != null ? Math.round(row.compositeScore) : '-' }}</b>
            <div class="composite-sub">
              匹配 {{ Math.round(row.score || 0) }} · {{ row.hasAssessment ? '测评 ' + Math.round(row.assessmentScore || 0) : '未测评' }}
            </div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="appType(row.status)" size="small" effect="light">{{ appLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="申请时间" width="170">
          <template #default="{ row }">{{ (row.applyTime || '').replace('T', ' ') }}</template>
        </el-table-column>
        <el-table-column label="拒绝原因" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.rejectReason || '-' }}</template>
        </el-table-column>
        <el-table-column width="170" align="right">
          <template #default="{ row }">
            <el-button v-if="['PENDING', 'WAITLIST'].includes(row.status)" link type="primary"
              @click="goAssessment(row)">去测评</el-button>
            <el-button v-if="row.status === 'PENDING'" link type="danger" @click="onCancel(row)">取消申请</el-button>
            <el-button v-if="row.status === 'WAITLIST'" link type="danger" @click="onCancel(row)">取消候补</el-button>
          </template>
        </el-table-column>
      </el-table>
      <EmptyState v-else title="还没有申请记录"
        description="去招募大厅看看有没有适合你的岗位,主动申请更容易被团队注意到。" icon="Document">
        <template #action>
          <el-button type="primary" @click="$router.push('/recruitments')">去招募大厅</el-button>
        </template>
      </EmptyState>
      <div class="pagination-bar" v-if="total > query.pageSize">
        <el-pagination background layout="prev, pager, next" :total="total" :page-size="query.pageSize"
          :current-page="query.pageNum" @current-change="p => { query.pageNum = p; load() }" />
      </div>
    </el-card>

    <el-card v-if="isStudent && tab === 'applications'" class="page-card" shadow="never">
      <template #header>
        <div class="card-head">
          <span>我的能力测评</span>
          <el-button link type="primary" @click="$router.push('/assessments')">测评中心</el-button>
        </div>
      </template>
      <el-table v-if="assessments.length" :data="assessments" class="nice-table">
        <el-table-column prop="teamName" label="团队" min-width="140" />
        <el-table-column prop="positionName" label="岗位" min-width="120" />
        <el-table-column label="得分" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="assessmentScoreType(row.score)" size="small" effect="light">{{ row.score }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="正确题数" width="110" align="center">
          <template #default="{ row }">{{ row.correctCount }} / {{ row.totalQuestions }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'SUBMITTED' ? 'success' : 'info'" size="small" effect="light">
              {{ assessmentStatus(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="提交时间" width="170">
          <template #default="{ row }">{{ (row.submitTime || '').replace('T', ' ') || '-' }}</template>
        </el-table-column>
        <el-table-column width="110" align="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openReview(row)">查看详情</el-button>
          </template>
        </el-table-column>
      </el-table>
      <EmptyState v-else title="暂无测评记录"
        description="申请岗位后可参加能力测评,测评成绩会参与综合分与稳定匹配计算。" icon="EditPen" />
    </el-card>

    <el-card v-if="!isStudent || tab === 'invitations'" class="page-card" shadow="never">
      <template v-if="!isStudent" #header>
        <div class="card-head"><span>指导教师邀请</span></div>
      </template>
      <el-table v-if="invitations.length" :data="invitations" class="nice-table">
        <el-table-column prop="teamName" label="团队" min-width="150" />
        <el-table-column v-if="!isStudent" label="邀请类型" width="130">
          <template #default>
            <el-tag type="warning" size="small" effect="light">担任指导教师</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="leaderName" label="邀请人" width="100" />
        <el-table-column prop="message" label="邀请消息" min-width="200" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="invType(row.status)" size="small" effect="light">{{ invLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="邀请时间" width="160">
          <template #default="{ row }">{{ (row.inviteTime || '').replace('T', ' ') }}</template>
        </el-table-column>
        <el-table-column label="有效期" width="160">
          <template #default="{ row }">
            <div v-if="row.expireTime" class="expire" :class="{ warn: expireWarn(row) }">
              {{ (row.expireTime || '').replace('T', ' ').slice(0, 16) }}
              <span v-if="row.status === 'PENDING'" class="dim">({{ expireHint(row) }})</span>
            </div>
            <span v-else class="dim">长期有效</span>
          </template>
        </el-table-column>
        <el-table-column width="140" align="right">
          <template #default="{ row }">
            <template v-if="row.status === 'PENDING' && !isExpired(row)">
              <el-button link type="success" @click="onRespond(row, true)">接受</el-button>
              <el-button link type="danger" @click="onRespond(row, false)">拒绝</el-button>
            </template>
            <span v-else-if="row.status === 'PENDING'" class="dim" style="font-size:12px">已过期</span>
          </template>
        </el-table-column>
      </el-table>
      <EmptyState v-else :title="isStudent ? '暂无收到的邀请' : '暂无指导教师邀请'"
        :description="isStudent ? '完善技能标签后,团队负责人更容易找到你,邀请也会更多。' : '团队负责人在团队详情中邀请你担任指导教师后,邀请会出现在这里。'"
        icon="Message" />
      <div class="pagination-bar" v-if="invTotal > invQuery.pageSize">
        <el-pagination background layout="prev, pager, next" :total="invTotal" :page-size="invQuery.pageSize"
          :current-page="invQuery.pageNum" @current-change="p => { invQuery.pageNum = p; load() }" />
      </div>
    </el-card>

    <AssessmentReviewDialog v-model="reviewVisible" :assessment-id="reviewId" />
  </div>
</template>

<script setup>
import { reactive, ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getMyApplications, cancelApplication, getMyInvitations, respondInvitation, getMyAssessments,
} from '../api'
import AssessmentReviewDialog from '../components/AssessmentReviewDialog.vue'
import { useAuthStore } from '../store/auth'

const router = useRouter()
const auth = useAuthStore()
const isStudent = computed(() => ['STUDENT', 'LEADER'].includes(auth.user?.role))

const tab = ref(isStudent.value ? 'applications' : 'invitations')
const list = ref([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 10 })
const invitations = ref([])
const invTotal = ref(0)
const invQuery = reactive({ pageNum: 1, pageSize: 10 })
const assessments = ref([])
const reviewVisible = ref(false)
const reviewId = ref(null)

const openReview = row => {
  reviewId.value = row.id
  reviewVisible.value = true
}

const appLabel = s => ({
  PENDING: '待审核', APPROVED: '已通过', REJECTED: '已拒绝', WAITLIST: '候补中', LEFT: '已离队',
}[s] || s)
const appType = s => ({
  PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger', WAITLIST: 'warning', LEFT: 'info',
}[s] || 'info')
const invLabel = s => ({ PENDING: '待响应', ACCEPTED: '已接受', REJECTED: '已拒绝', EXPIRED: '已过期' }[s] || s)
const invType = s => ({ PENDING: 'warning', ACCEPTED: 'success', REJECTED: 'danger', EXPIRED: 'info' }[s] || 'info')
const assessmentStatus = s => ({ SUBMITTED: '已提交', FINISHED: '已完成', EXPIRED: '已超时' }[s] || s || '已提交')
const assessmentScoreType = s => (s >= 80 ? 'success' : s >= 60 ? 'warning' : 'info')

const isExpired = row => {
  if (row.status === 'EXPIRED') return true
  if (row.status !== 'PENDING' || !row.expireTime) return false
  return new Date(String(row.expireTime).replace('T', ' ').replace(/-/g, '/')) < new Date()
}
const daysLeft = row => {
  if (!row.expireTime) return null
  const end = new Date(String(row.expireTime).replace('T', ' ').replace(/-/g, '/')).getTime()
  return Math.ceil((end - Date.now()) / 86400000)
}
const expireHint = row => {
  if (isExpired(row)) return '已过期'
  const d = daysLeft(row)
  return d === 0 ? '今日到期' : `剩余 ${d} 天`
}
const expireWarn = row => row.status === 'PENDING' && (isExpired(row) || daysLeft(row) <= 2)

const load = async () => {
  if (tab.value === 'applications') {
    const [{ data }, myAssessments] = await Promise.all([
      getMyApplications({ ...query }),
      getMyAssessments().catch(() => ({ data: [] })),
    ])
    list.value = data.list
    total.value = data.total
    assessments.value = myAssessments.data || []
  } else {
    const { data } = await getMyInvitations({ ...invQuery })
    invitations.value = data.list
    invTotal.value = data.total
  }
}

const goAssessment = row => {
  if (!row.recruitmentId) {
    ElMessage.warning('该申请缺少岗位信息,无法进入测评')
    return
  }
  router.push({ path: '/assessments', query: { recruitmentId: row.recruitmentId } })
}

const onCancel = row => {
  const waitlist = row.status === 'WAITLIST'
  ElMessageBox.confirm(waitlist ? '确定退出该岗位的候补队列?' : '确定取消该申请?',
    waitlist ? '取消候补' : '取消申请', { type: 'warning' })
    .then(async () => {
      await cancelApplication(row.id)
      ElMessage.success(waitlist ? '已退出候补' : '已取消')
      load()
    }).catch(() => {})
}

const onRespond = (row, accept) => {
  const action = accept ? '接受' : '拒绝'
  const advisor = !isStudent.value
  const tip = advisor
    ? `确定${action}「${row.teamName}」的指导教师邀请?`
    : `确定${action}「${row.teamName}」的邀请?`
  ElMessageBox.confirm(tip, '响应邀请', { type: accept ? 'success' : 'warning' })
    .then(async () => {
      await respondInvitation(row.id, { accept })
      ElMessage.success(accept ? (advisor ? '已接受,你已成为该团队指导教师' : '已接受,欢迎加入!') : '已拒绝')
      load()
    }).catch(() => {})
}

onMounted(load)
</script>

<style scoped>
.nice-table :deep(.el-table__header th) {
  background: var(--brand-50); color: var(--brand-800); font-weight: 600;
}
.nice-table :deep(.el-table__row td) { padding: 12px 0; }
.expire { font-size: 12px; color: var(--ink-2); }
.expire.warn { color: #c0392b; font-weight: 600; }
.composite-score { font-size: 14px; color: var(--brand-700); }
.composite-sub { font-size: 11px; color: var(--ink-3); margin-top: 2px; }
</style>
