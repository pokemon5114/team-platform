<template>
  <div>
    <PageHeader title="能力测评" subtitle="完成岗位能力测评,成绩将计入综合评分与双向志愿匹配" icon="EditPen">
      <template #actions>
        <el-button plain @click="$router.push('/my-applications')">我的申请</el-button>
      </template>
    </PageHeader>

    <!-- 未指定岗位:说明与我的测评记录 -->
    <template v-if="!recruitmentId">
      <el-card class="page-card" shadow="never">
        <div class="intro">
          <div class="intro-icon"><el-icon :size="24"><EditPen /></el-icon></div>
          <div class="intro-body">
            <div class="intro-title">岗位测评由队长出题</div>
            <div class="intro-desc">
              测评题目由你申请团队的队长按岗位要求亲自设置,不用系统公共题库。申请岗位提交后可直接开始测评;也可以稍后在「我的申请」中点击「去测评」。
            </div>
            <div class="intro-actions">
              <el-button type="primary" @click="$router.push('/my-applications')">查看我的申请</el-button>
              <el-button plain @click="$router.push('/recruitments')">去招募大厅</el-button>
            </div>
          </div>
        </div>
      </el-card>

      <el-card class="page-card" shadow="never" v-loading="recordsLoading">
        <template #header><div class="card-head"><span>我的测评记录</span></div></template>
        <el-table v-if="records.length" :data="records" class="nice-table">
          <el-table-column prop="teamName" label="团队" min-width="140" />
          <el-table-column prop="positionName" label="岗位" min-width="120" />
          <el-table-column label="得分" width="90" align="center">
            <template #default="{ row }">
              <el-tag :type="scoreType(row.score)" size="small" effect="light">{{ row.score }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="客观题答对" width="110" align="center">
            <template #default="{ row }">{{ row.correctCount }} 题</template>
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
        <EmptyState v-else title="暂无测评记录" description="完成岗位测评后,成绩与答题情况会显示在这里。" icon="Document" />
      </el-card>
    </template>

    <!-- 提交结果 -->
    <template v-else-if="result">
      <el-card class="page-card result-card" shadow="never">
        <div class="result-body">
          <div class="result-badge"><el-icon :size="26"><Trophy /></el-icon></div>
          <div class="result-title">测评已提交</div>
          <div class="result-score">{{ result.score }}<span>分</span></div>
          <div class="result-meta">
            答对 {{ result.correctCount }} / {{ result.objectiveTotal ?? result.totalQuestions }} 道客观题
            <span v-if="result.subjectiveCount"> · 开放题 {{ result.subjectiveCount }} 题已提交(不计自动分)</span>
            <span v-if="result.positionName"> · {{ result.positionName }}</span>
          </div>
          <div class="result-actions">
            <el-button type="primary" @click="openReview()">查看答题解析</el-button>
            <el-button plain @click="$router.push('/my-applications')">返回我的申请</el-button>
            <el-button plain @click="$router.push('/assessments')">查看测评记录</el-button>
          </div>
        </div>
      </el-card>
    </template>

    <!-- 试卷 -->
    <template v-else>
      <el-card class="page-card" shadow="never" v-loading="loading">
        <template #header>
          <div class="card-head">
            <span>{{ paper ? paper.positionName : '测评试卷' }}</span>
            <div v-if="paper" class="paper-head-right">
              <span class="dim">共 {{ paper.questions?.length || 0 }} 题 · 限时 {{ paper.durationMinutes }} 分钟</span>
              <el-tag :type="expired || remainingSec <= 60 ? 'danger' : 'warning'" effect="light">
                {{ countdownText }}
              </el-tag>
            </div>
          </div>
        </template>

        <template v-if="paper">
          <el-alert v-if="expired" type="error" :closable="false" show-icon
            title="测评已超时,已禁止交卷,请返回申请列表重新进入" class="paper-alert" />
          <div v-for="(q, qi) in paper.questions" :key="q.id" class="question">
            <div class="q-title">
              <span class="q-no">{{ qi + 1 }}</span>
              <span>{{ q.question }}</span>
              <el-tag v-if="q.type === 'TEXT'" size="small" type="warning" effect="plain" class="q-type">
                开放题
              </el-tag>
            </div>
            <div v-if="q.type === 'TEXT'" class="q-textarea">
              <el-input v-model="answers[q.id]" type="textarea" :rows="3" maxlength="1000" show-word-limit
                :disabled="expired" placeholder="请用文字作答，本题由团队负责人查看，不计入自动分" />
            </div>
            <el-radio-group v-else v-model="answers[q.id]" :disabled="expired" class="q-options">
              <el-radio v-for="(opt, oi) in q.options" :key="oi" :value="letters[oi]" border>
                {{ letters[oi] }}. {{ opt }}
              </el-radio>
            </el-radio-group>
          </div>
          <div class="paper-foot">
            <span class="dim">已作答 {{ answeredCount }} / {{ paper.questions.length }} 题</span>
            <el-button type="primary" size="large" :loading="submitting" :disabled="expired" @click="onSubmit">
              提交测评
            </el-button>
          </div>
        </template>
        <EmptyState v-else-if="!loading" title="暂无可参加的测评"
          description="该岗位尚未生成测评试卷,或你已完成过测评。" icon="EditPen" />
      </el-card>
    </template>

    <AssessmentReviewDialog v-model="reviewVisible" :assessment-id="reviewId" />
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAssessmentPaper, submitAssessment, getMyAssessments } from '../api'
import AssessmentReviewDialog from '../components/AssessmentReviewDialog.vue'

const route = useRoute()
const recruitmentId = computed(() => route.query.recruitmentId || null)
const letters = ['A', 'B', 'C', 'D']

const paper = ref(null)
const loading = ref(false)
const submitting = ref(false)
const result = ref(null)
const answers = reactive({})
const remainingSec = ref(0)
const expired = ref(false)
let timer = null

const records = ref([])
const recordsLoading = ref(false)
const reviewVisible = ref(false)
const reviewId = ref(null)

const openReview = row => {
  const id = row?.id || result.value?.id
  if (!id) return
  reviewId.value = id
  reviewVisible.value = true
}

const scoreType = s => (s >= 80 ? 'success' : s >= 60 ? 'warning' : 'info')

const parseTime = v => new Date(String(v).replace('T', ' ').replace(/-/g, '/')).getTime()

const countdownText = computed(() => {
  const m = String(Math.floor(remainingSec.value / 60)).padStart(2, '0')
  const s = String(remainingSec.value % 60).padStart(2, '0')
  return `剩余 ${m}:${s}`
})

const answeredCount = computed(() =>
  paper.value ? paper.value.questions.filter(q => answers[q.id]).length : 0)

const updateRemaining = () => {
  if (!paper.value?.expiresAt) return
  const diff = parseTime(paper.value.expiresAt) - Date.now()
  remainingSec.value = Math.max(0, Math.floor(diff / 1000))
  if (remainingSec.value === 0 && !expired.value) {
    expired.value = true
    clearInterval(timer)
    ElMessage.warning('测评已超时,交卷已禁用')
  }
}

const loadPaper = async () => {
  loading.value = true
  try {
    const { data } = await getAssessmentPaper(recruitmentId.value)
    paper.value = data
    updateRemaining()
    if (!expired.value) timer = setInterval(updateRemaining, 1000)
  } catch { /* 拦截器已提示 */ } finally {
    loading.value = false
  }
}

const loadRecords = async () => {
  recordsLoading.value = true
  try {
    const { data } = await getMyAssessments()
    records.value = data || []
  } catch { records.value = [] } finally {
    recordsLoading.value = false
  }
}

const onSubmit = async () => {
  if (expired.value) {
    ElMessage.warning('测评已超时,无法提交')
    return
  }
  const unanswered = paper.value.questions.length - answeredCount.value
  try {
    await ElMessageBox.confirm(
      unanswered > 0 ? `还有 ${unanswered} 题未作答,确定交卷?` : '确定提交测评?提交后不可修改。',
      '提交测评',
      { type: unanswered > 0 ? 'warning' : 'info' },
    )
  } catch { return }

  submitting.value = true
  try {
    const payload = paper.value.questions
      .filter(q => answers[q.id])
      .map(q => ({ questionId: q.id, chosen: answers[q.id] }))
    const { data } = await submitAssessment(paper.value.assessmentId, { answers: payload })
    result.value = { positionName: paper.value.positionName, ...data }
    clearInterval(timer)
    ElMessage.success('测评已提交')
  } catch { /* 拦截器已提示 */ } finally {
    submitting.value = false
  }
}

onMounted(() => {
  if (recruitmentId.value) loadPaper()
  else loadRecords()
})

onUnmounted(() => clearInterval(timer))
</script>

<style scoped>
.intro { display: flex; gap: 16px; align-items: flex-start; }
.intro-icon {
  width: 52px; height: 52px; border-radius: 14px; flex-shrink: 0;
  display: flex; align-items: center; justify-content: center;
  background: linear-gradient(135deg, var(--brand-50), var(--accent-soft)); color: var(--brand-700);
  border: 1px solid rgba(115, 201, 191, 0.32);
}
.intro-title { font-size: 15px; font-weight: 600; color: var(--ink); }
.intro-desc { margin-top: 6px; font-size: 13px; color: var(--ink-2); line-height: 1.7; }
.intro-actions { margin-top: 14px; display: flex; gap: 10px; flex-wrap: wrap; }

.nice-table :deep(.el-table__header th) {
  background: var(--brand-50); color: var(--brand-800); font-weight: 600;
}

.paper-head-right { display: flex; align-items: center; gap: 12px; }
.paper-alert { margin-bottom: 14px; }
.question {
  padding: 16px 18px; margin-bottom: 12px; border-radius: var(--radius);
  background: var(--brand-50); border: 1px solid var(--brand-100);
}
.question:last-of-type { margin-bottom: 0; }
.q-title {
  display: flex; gap: 10px; font-size: 14px; color: var(--ink);
  line-height: 1.7; font-weight: 500;
}
.q-no {
  width: 22px; height: 22px; border-radius: 50%; flex-shrink: 0; margin-top: 1px;
  display: inline-flex; align-items: center; justify-content: center;
  background: var(--card); color: var(--brand-700); font-size: 12px; font-weight: 600;
  border: 1px solid var(--brand-100);
}
.q-options { display: flex; flex-direction: column; gap: 8px; margin-top: 12px; padding-left: 32px; }
.q-type { margin-left: auto; flex-shrink: 0; }
.q-textarea { margin-top: 12px; padding-left: 32px; }
.q-options :deep(.el-radio) { margin-right: 0; }
.q-options :deep(.el-radio.is-bordered) { height: auto; padding: 8px 12px; border-radius: var(--radius-sm); }
.paper-foot {
  display: flex; justify-content: space-between; align-items: center;
  margin-top: 18px; padding-top: 16px; border-top: 1px dashed var(--line);
}

.result-card { background: linear-gradient(150deg, #ffffff 0%, #f7fbfa 100%); }
.result-body { display: flex; flex-direction: column; align-items: center; padding: 24px 0 12px; text-align: center; }
.result-badge {
  width: 62px; height: 62px; border-radius: 20px;
  display: flex; align-items: center; justify-content: center;
  background: linear-gradient(135deg, var(--brand-50), var(--accent-soft)); color: var(--brand-700);
  border: 1px solid var(--brand-100);
}
.result-title { margin-top: 14px; font-size: 16px; font-weight: 600; color: var(--ink); }
.result-score { margin-top: 6px; font-size: 46px; font-weight: 700; color: var(--brand-600); line-height: 1.2; }
.result-score span { font-size: 16px; font-weight: 500; color: var(--ink-3); margin-left: 4px; }
.result-meta { margin-top: 6px; font-size: 13px; color: var(--ink-2); }
.result-actions { margin-top: 20px; display: flex; gap: 10px; flex-wrap: wrap; justify-content: center; }
</style>
