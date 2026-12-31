<template>
  <div>
    <PageHeader title="招募大厅" :subtitle="pageSubtitle" icon="Promotion">
      <template #actions>
        <el-button v-if="isStudent" plain @click="openPreferences">填报志愿</el-button>
        <el-button plain @click="load">刷新</el-button>
      </template>
    </PageHeader>

    <el-card class="page-card" shadow="never">
      <el-tabs v-model="tab" @tab-change="load" class="rec-tabs">
        <el-tab-pane label="全部招募" name="all" />
        <el-tab-pane v-if="isStudent" label="为我推荐" name="recommend" />
      </el-tabs>
      <div class="filter-toolbar">
        <template v-if="tab === 'all'">
          <el-input v-model="query.keyword" placeholder="搜索岗位 / 技能" clearable class="filter-input"
            @keyup.enter="load" @clear="load">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <el-select v-model="query.status" placeholder="岗位状态" clearable class="filter-select" @change="load">
            <el-option label="开放中" value="OPEN" />
            <el-option label="已关闭" value="CLOSED" />
            <el-option label="已满" value="FULL" />
          </el-select>
          <el-button type="primary" @click="load">搜索</el-button>
          <div class="toolbar-spacer" />
          <span class="result-count">共 <b>{{ total }}</b> 个岗位</span>
        </template>
        <div v-else class="rec-tip">
          <el-icon><MagicStick /></el-icon>
          根据你的技能标签、能力档案与每周投入时间智能匹配,匹配度越高越靠前
        </div>
      </div>
    </el-card>

    <template v-if="tab === 'all'">
      <div class="content-grid">
        <template v-for="r in displayList" :key="r.id">
          <ClosedFoldBar v-if="r.divider" :title="`已关闭 · ${r.count} 个岗位`"
            hint="岗位已关闭,不再接受申请,展开仅用于回顾" :expanded="showClosed"
            @toggle="showClosed = !showClosed" />
          <article v-else class="rec-card hoverable">
            <div class="rec-head">
            <b class="rec-title">{{ r.positionName }}</b>
            <div class="rec-head-tags">
              <el-tag v-if="!r.assessmentMode || r.assessmentMode === 'REQUIRED'" size="small" type="info" effect="plain">必测</el-tag>
              <el-tag v-else-if="r.assessmentMode === 'OPTIONAL'" size="small" type="info" effect="plain">选测</el-tag>
              <el-tag v-else-if="r.assessmentMode === 'AFTER_APPLY'" size="small" type="info" effect="plain">先申请后测</el-tag>
              <el-tag v-if="!r.questionCount" size="small" type="warning" effect="plain">待出题</el-tag>
              <el-tag :type="recType(r.status)" size="small" effect="light">{{ recLabel(r.status) }}</el-tag>
              <el-tooltip v-if="isStudent" content="举报该岗位" placement="top">
                <button class="rec-report report-link" aria-label="举报该岗位" @click="openReport(r)">
                  <el-icon :size="14"><Warning /></el-icon>
                </button>
              </el-tooltip>
            </div>
          </div>
          <div class="rec-team">
            <el-icon><OfficeBuilding /></el-icon>{{ r.teamName }}
            <el-tag v-if="r.teamStatus === 'RECRUITING'" size="small" type="success" effect="plain">招募中</el-tag>
          </div>
          <div class="rec-desc">{{ r.jobDescription || '暂无岗位描述' }}</div>
          <div class="rec-tags">
            <span v-for="t in (r.skillRequirements || [])" :key="t" class="chip">{{ t }}</span>
          </div>
          <div class="rec-stats">
            <span>已录用 <b>{{ r.approvedNumber || 0 }}</b>/{{ r.neededNumber || 0 }}</span>
            <span>待处理 <b>{{ r.currentNumber || 0 }}</b></span>
            <span>候补 <b>{{ r.waitlistNumber || 0 }}</b></span>
          </div>
          <div v-if="isWaitlist(r)" class="rec-full-tip">名额已满,可申请候补</div>
          <div class="rec-foot">
            <span>剩余名额 {{ r.remainingNumber != null ? r.remainingNumber : '-' }}</span>
            <div class="rec-foot-actions">
              <template v-if="isStudent">
                <el-button text size="small" @click="onExplain(r)">匹配说明</el-button>
                <el-button text size="small" @click="onChat(r)">沟通</el-button>
                <el-button v-if="r.assessmentMode && r.assessmentMode !== 'REQUIRED' && r.questionCount"
                  text size="small" @click="goAssessment(r)">去测评</el-button>
              </template>
              <el-button type="primary" size="small" :disabled="!canApply(r)" :title="applyTitle(r)" @click="onApply(r)">
                {{ isWaitlist(r) ? '申请候补' : '申请加入' }}
              </el-button>
            </div>
          </div>
        </article>
        </template>
      </div>
      <EmptyState v-if="!list.length" title="暂无招募信息"
        description="当前没有开放中的招募岗位,换个关键词或状态筛选看看。" icon="Promotion" />
      <div class="pagination-bar" v-if="total > query.pageSize">
        <el-pagination background layout="prev, pager, next" :total="total"
          :page-size="query.pageSize" :current-page="query.pageNum" @current-change="p => { query.pageNum = p; load() }" />
      </div>
    </template>

    <template v-else>
      <div class="rcmd-list">
        <el-card v-for="r in recommendations" :key="r.recruitment.id" class="page-card rcmd-card" shadow="never">
          <div class="rcmd-row">
            <div class="rcmd-score">
              <el-progress type="dashboard" :percentage="r.score" :width="76" :stroke-width="7">
                <span class="score-num">{{ r.score }}</span>
              </el-progress>
              <span class="score-label">匹配度</span>
              <el-tag v-if="r.matchLevel" size="small" effect="plain" :type="levelType(r.matchLevel)">
                {{ levelLabel(r.matchLevel) }}
              </el-tag>
            </div>
            <div class="rcmd-body">
              <div class="rec-head">
                <b>{{ r.recruitment.positionName }}</b>
                <el-tag v-if="!r.recruitment.assessmentMode || r.recruitment.assessmentMode === 'REQUIRED'" size="small" type="info" effect="plain">必测</el-tag>
                <el-tag v-else-if="r.recruitment.assessmentMode === 'OPTIONAL'" size="small" type="info" effect="plain">选测</el-tag>
                <el-tag v-else size="small" type="info" effect="plain">先申请后测</el-tag>
                <el-tag size="small" effect="plain">{{ r.recruitment.teamName }}</el-tag>
              </div>
              <div class="rec-desc">{{ r.recruitment.jobDescription || '暂无岗位描述' }}</div>
              <div class="rec-tags">
                <el-tag v-for="t in (r.recruitment.skillRequirements || [])" :key="t" size="small" effect="plain"
                  :type="r.matchedTags.includes(t) ? 'success' : 'info'">{{ t }}</el-tag>
              </div>
              <div v-if="r.reason" class="rec-reason">{{ r.reason }}</div>
              <div class="rec-stats">
                <span>已录用 <b>{{ r.recruitment.approvedNumber || 0 }}</b>/{{ r.recruitment.neededNumber || 0 }}</span>
                <span>待处理 <b>{{ r.recruitment.currentNumber || 0 }}</b></span>
                <span>候补 <b>{{ r.recruitment.waitlistNumber || 0 }}</b></span>
              </div>
            </div>
            <div class="rec-foot-actions">
              <template v-if="isStudent">
                <el-button text size="small" @click="onExplain(r.recruitment)">匹配说明</el-button>
                <el-button text size="small" @click="onChat(r.recruitment)">沟通</el-button>
              </template>
              <el-button type="primary" size="small" :disabled="!canApply(r.recruitment)"
                :title="applyTitle(r.recruitment)"
                @click="onApply(r.recruitment)">{{ isWaitlist(r.recruitment) ? '申请候补' : '申请加入' }}</el-button>
            </div>
          </div>
        </el-card>
      </div>
      <EmptyState v-if="!recommendations.length" title="暂无匹配岗位"
        description="完善「个人中心」中的技能标签与能力档案后,系统会为你推荐更合适的岗位。" icon="MagicStick">
        <template #action>
          <el-button type="primary" @click="$router.push('/profile')">去完善档案</el-button>
        </template>
      </EmptyState>
    </template>

    <!-- 申请加入 / 候补:与团队详情共用同一弹窗 -->
    <ApplyRecruitmentDialog v-model="applyVisible" :recruitment="currentRec" @submitted="load" />

    <!-- 匹配原因说明:解释这个岗位为什么适合我 -->
    <MatchExplainDialog ref="explainRef" />

    <!-- 填报志愿 -->
    <el-dialog v-model="prefVisible" title="填报志愿" width="580px">
      <div class="rec-tip pref-tip">
        <el-icon><Sort /></el-icon>
        选择顺序即志愿优先级,最多 5 个;系统会按双向志愿稳定匹配算法为你匹配团队
      </div>
      <el-select v-model="prefIds" multiple filterable :multiple-limit="5" placeholder="选择开放岗位"
        style="width:100%" v-loading="prefLoading">
        <el-option v-for="r in openOptions" :key="r.id" :label="`${r.teamName} · ${r.positionName}`" :value="r.id" />
      </el-select>
      <div v-if="prefIds.length" class="pref-order">
        <div v-for="(id, i) in prefIds" :key="id" class="pref-order-item">
          <span class="pref-rank">{{ i + 1 }}</span>
          <span>{{ positionLabel(id) }}</span>
        </div>
      </div>
      <div v-else-if="!prefLoading" class="dim pref-empty">暂未选择岗位,可先到招募大厅浏览开放中的岗位。</div>
      <template #footer>
        <el-button @click="prefVisible = false">取消</el-button>
        <el-button type="primary" :loading="prefSaving" @click="onSavePreferences">保存志愿</el-button>
      </template>
    </el-dialog>
    <ReportDialog v-model="reportVisible" :target="reportTarget" />
  </div>
</template>

<script setup>
import { reactive, ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  getRecruitments, getRecommendations,
  getMyMatchPreferences, saveMatchPreferences,
  openRecruitmentChat,
} from '../api'
import { useAuthStore } from '../store/auth'
import { useChatStore } from '../store/chat'
import ClosedFoldBar from '../components/ClosedFoldBar.vue'
import ApplyRecruitmentDialog from '../components/ApplyRecruitmentDialog.vue'
import MatchExplainDialog from '../components/MatchExplainDialog.vue'
import ReportDialog from '../components/ReportDialog.vue'
import { useClosedFold } from '../composables/useClosedFold'
import { useAssessmentGate } from '../composables/useAssessmentGate'

const auth = useAuthStore()
const chat = useChatStore()
const isStudent = computed(() => ['STUDENT', 'LEADER'].includes(auth.user?.role))
const pageSubtitle = computed(() => isStudent.value
  ? '按岗位技能找到合适的团队,或看看系统为你推荐的岗位'
  : '浏览各团队正在招募的岗位与技能要求')

const reportVisible = ref(false)
const reportTarget = ref({ type: 'RECRUITMENT', id: null, name: '' })
const openReport = r => {
  reportTarget.value = {
    type: 'RECRUITMENT', id: r.id, name: `${r.teamName || ''} · ${r.positionName || '该岗位'}`.trim(),
  }
  reportVisible.value = true
}

const tab = ref('all')
const list = ref([])
const recommendations = ref([])
const total = ref(0)
const query = reactive({ keyword: '', status: '', pageNum: 1, pageSize: 12 })

const recLabel = s => ({ OPEN: '开放中', CLOSED: '已关闭', FULL: '已满' }[s] || s)
const levelLabel = l => ({ HIGH: '高度匹配', MEDIUM: '较为匹配', LOW: '可尝试' }[l] || l)
const levelType = l => ({ HIGH: 'success', MEDIUM: 'warning', LOW: 'info' }[l] || 'info')
const recType = s => ({ OPEN: 'success', CLOSED: 'info', FULL: 'warning' }[s] || 'info')

// 已关闭岗位默认折叠,和竞赛中心的已截止竞赛保持一致
// 主列表请求已排除已关闭岗位,已关闭岗位单独拉取,避免分页被已关闭内容占满
const closedRecruitments = ref([])
const foldSource = computed(() => query.status === 'CLOSED'
  ? list.value
  : [...list.value, ...closedRecruitments.value])
const { expanded: showClosed, items: displayList } = useClosedFold(
  foldSource, r => r.status === 'CLOSED', { forceFlat: () => query.status === 'CLOSED' })

const isFull = r => r.status === 'FULL' ||
  (r.neededNumber != null && (r.approvedNumber || 0) >= r.neededNumber)
// 只有还在招募中的满额岗位才开放候补,已关闭不再提示候补
const isWaitlist = r => r.status !== 'CLOSED' && isFull(r)
const canApply = r => ['OPEN', 'FULL'].includes(r.status) && isStudent.value
const applyTitle = r => {
  if (!isStudent.value) return '仅学生可申请加入团队'
  return r.status === 'CLOSED' ? '该岗位已关闭' : ''
}

// 空字符串参数会被后端当作过滤条件,发送前剔除
const clean = o => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== '' && v !== null && v !== undefined))

const load = async () => {
  if (tab.value === 'all') {
    // 未筛选状态时,分页只统计进行中的岗位,已关闭岗位单独取一页用于折叠展示
    const params = clean({
      ...query,
      ...(query.status ? {} : { excludeClosed: true }),
    })
    const { data } = await getRecruitments(params)
    list.value = data.list
    total.value = data.total
    if (query.status) {
      closedRecruitments.value = []
    } else {
      const closedParams = clean({ keyword: query.keyword, status: 'CLOSED', pageNum: 1, pageSize: 100 })
      const closedRes = await getRecruitments(closedParams)
      closedRecruitments.value = closedRes.data.list || []
    }
  } else {
    try {
      const { data } = await getRecommendations()
      recommendations.value = data
    } catch {
      recommendations.value = []
    }
  }
}

// ---------- 申请弹窗 ----------
const applyVisible = ref(false)
const currentRec = ref(null)

const router = useRouter()
const { ensureAssessed, load: loadAssessments } = useAssessmentGate()

// 选测/先申请后测岗位:学生可主动前往测评,提前取得成绩
const goAssessment = r => router.push({ path: '/assessments', query: { recruitmentId: r.id } })

const onApply = async r => {
  if (!r.questionCount) {
    ElMessage.warning('该岗位队长还在准备测评题,暂时不能申请')
    return
  }
  // 未完成该岗位测评时,先提示去测评或退出
  if (!(await ensureAssessed(r))) {
    return
  }
  currentRec.value = r
  applyVisible.value = true
}

// ---------- 匹配原因说明 ----------
// 展示四维得分拆解、命中/待补技能与提升建议
const explainRef = ref(null)
const onExplain = r => explainRef.value?.open(r.id)

// ---------- 候选人沟通 ----------
// 与团队负责人直接沟通:打开(或建立)会话后在右下角悬浮窗中聊天
const onChat = async r => {
  try {
    const { data } = await openRecruitmentChat(r.id)
    await chat.loadChats()
    await chat.showChat(data)
  } catch { /* 拦截器已提示 */ }
}

// ---------- 填报志愿 ----------
const prefVisible = ref(false)
const prefLoading = ref(false)
const prefSaving = ref(false)
const prefIds = ref([])
const openOptions = ref([])

const positionLabel = id => {
  const r = openOptions.value.find(item => item.id === id)
  return r ? `${r.teamName} · ${r.positionName}` : `岗位 #${id}`
}

const openPreferences = async () => {
  prefVisible.value = true
  prefLoading.value = true
  try {
    const [recsRes, prefsRes] = await Promise.all([
      getRecruitments({ status: 'OPEN', pageNum: 1, pageSize: 100 }).catch(() => ({ data: { list: [] } })),
      getMyMatchPreferences().catch(() => ({ data: [] })),
    ])
    openOptions.value = recsRes.data.list || []
    const prefs = prefsRes.data
    const ids = Array.isArray(prefs) ? prefs : (prefs?.recruitmentIds || [])
    prefIds.value = ids
      .map(v => (v && typeof v === 'object' ? (v.recruitmentId ?? v.id) : v))
      .filter(v => v != null)
  } finally {
    prefLoading.value = false
  }
}

const onSavePreferences = async () => {
  prefSaving.value = true
  try {
    await saveMatchPreferences(prefIds.value)
    ElMessage.success('志愿已保存')
    prefVisible.value = false
  } catch { /* 拦截器已提示 */ } finally {
    prefSaving.value = false
  }
}

onMounted(() => {
  load()
  // 学生进入页面预加载测评记录,后续点击申请无需再请求
  if (isStudent.value) {
    loadAssessments().catch(() => {})
  }
})
</script>

<style scoped>
.rec-tabs { margin-bottom: 4px; }
.rec-tip {
  display: flex; align-items: center; gap: 8px;
  color: var(--brand-700); font-size: 13px;
  background: var(--brand-50); border: 1px solid var(--brand-100);
  padding: 8px 14px; border-radius: var(--radius);
}
.rec-tip .el-icon { color: var(--accent); }

.rec-card {
  cursor: default; border-radius: var(--radius-lg); position: relative; overflow: hidden;
  background: var(--card); border: 1px solid var(--line); box-shadow: var(--shadow-1);
  padding: 18px 20px 16px; transition: transform 0.2s ease, box-shadow 0.2s ease;
}
.rec-card::before {
  content: ''; position: absolute; top: 0; left: 0; right: 0; height: 3px;
  background: linear-gradient(90deg, var(--clay), var(--accent), var(--brand-400));
}
.rec-card::after {
  content: ''; position: absolute; inset: 0; pointer-events: none;
  background: linear-gradient(115deg, transparent 25%, rgba(255, 255, 255, 0.58) 48%, transparent 70%);
  transform: translateX(-125%); transition: transform 0.65s var(--ease-out);
}
.rec-card:hover::after { transform: translateX(125%); }
.rec-card:hover { transform: translateY(-3px); box-shadow: var(--shadow-2); }
.rec-head { display: flex; justify-content: space-between; align-items: center; gap: 10px; }
.rec-head-tags { display: flex; gap: 6px; align-items: center; margin-left: auto; }
.rec-title { font-size: 16px; color: var(--ink); }
.rec-team {
  color: var(--ink-2); font-size: 12px; margin: 8px 0; display: flex; align-items: center; gap: 6px;
}
.rec-desc {
  color: var(--ink-2); font-size: 13px; min-height: 40px; line-height: 1.6; overflow: hidden;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical;
}
.rec-tags { display: flex; gap: 6px; flex-wrap: wrap; margin: 10px 0 0; }
.rec-stats {
  display: flex; gap: 14px; flex-wrap: wrap; margin-top: 12px;
  color: var(--ink-3); font-size: 12px;
}
.rec-stats b { color: var(--brand-700); font-size: 13px; }
.rec-full-tip {
  margin-top: 10px; padding: 6px 10px; border-radius: var(--radius-sm);
  background: var(--accent-soft); color: var(--accent-strong);
  font-size: 12px; border: 1px solid rgba(181, 154, 97, 0.28);
}
.rec-foot {
  display: flex; justify-content: space-between; align-items: center;
  color: var(--ink-3); font-size: 12px; margin-top: 14px;
  padding-top: 12px; border-top: 1px dashed var(--line);
}
.rec-foot-actions { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; justify-content: flex-end; }
.rec-foot-actions :deep(.el-button) { margin-left: 0; }
/* 举报收进标题栏,避免和申请、测评混在操作区里 */
.rec-report {
  display: inline-flex; align-items: center; justify-content: center;
  width: 22px; height: 22px; border-radius: 6px; cursor: pointer;
  border: 1px solid transparent; background: transparent; color: var(--ink-3);
  transition: all var(--motion-fast) var(--ease-out);
}
.rec-report:hover { color: var(--clay); border-color: var(--line); background: var(--card); }

.rec-reason {
  margin-top: 8px; font-size: 11.5px; color: var(--brand-700);
  background: var(--brand-50); border-left: 2px solid var(--brand-400);
  padding: 5px 9px; border-radius: 0 var(--radius-sm) var(--radius-sm) 0;
}
.rcmd-list { display: flex; flex-direction: column; gap: 14px; }
.rcmd-card { border-radius: var(--radius-lg); }
.rcmd-row { display: flex; align-items: center; gap: 22px; }
.rcmd-body { flex: 1; min-width: 0; }
.rcmd-score { display: flex; flex-direction: column; align-items: center; gap: 2px; }
.score-num { font-size: 15px; font-weight: 700; color: var(--brand-600); }
.score-label { font-size: 12px; color: var(--ink-3); }

.pref-tip { margin-bottom: 12px; }
.pref-order { margin-top: 12px; display: flex; flex-direction: column; gap: 6px; }
.pref-order-item { display: flex; align-items: center; gap: 8px; font-size: 13px; color: var(--ink-2); }
.pref-rank {
  width: 20px; height: 20px; border-radius: 50%; flex-shrink: 0;
  display: inline-flex; align-items: center; justify-content: center;
  background: var(--brand-50); color: var(--brand-700); font-size: 11px; font-weight: 600;
}
.pref-empty { margin-top: 12px; font-size: 12px; }
</style>
