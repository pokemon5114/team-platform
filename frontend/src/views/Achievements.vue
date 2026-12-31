<template>
  <div>
    <PageHeader title="成果中心" :subtitle="pageSubtitle" icon="Files">
      <template #actions>
        <el-button plain @click="load">刷新</el-button>
        <el-button v-if="!isAdminRole" type="primary" @click="openCreate">{{ isTeacherRole ? '上传示例模板' : '上传成果' }}</el-button>
      </template>
    </PageHeader>

    <div class="stats">
      <StatTile v-for="s in statTiles" :key="s.label" v-bind="s" />
    </div>

    <el-card class="page-card">
      <template #header>
        <div class="card-head">
          <div class="card-title">成果列表</div>
          <div class="filters">
            <el-radio-group v-model="scope" size="small" @change="load">
              <el-radio-button value="all">{{ isStudent ? '本团队相关' : '全部' }}</el-radio-button>
              <el-radio-button value="templates">示例模板</el-radio-button>
              <el-radio-button v-if="!isAdminRole" value="mine">我上传的</el-radio-button>
            </el-radio-group>
            <el-select v-model="category" size="small" placeholder="全部分类" clearable style="width:130px" @change="load">
              <el-option v-for="c in categories" :key="c.value" :label="c.label" :value="c.value" />
            </el-select>
            <el-select v-model="reviewStatus" size="small" placeholder="全部审核状态" clearable style="width:140px" @change="load">
              <el-option label="待审核" value="PENDING" />
              <el-option label="已通过" value="APPROVED" />
              <el-option label="已驳回" value="REJECTED" />
            </el-select>
          </div>
        </div>
      </template>

      <div class="grid" v-loading="loading">
        <article v-for="a in list" :key="a.id" class="ach hoverable">
          <div class="ach-icon" :class="a.category.toLowerCase()">
            <el-icon :size="20"><component :is="iconOf(a.category)" /></el-icon>
          </div>
          <div class="ach-body">
            <div class="ach-title">
              {{ a.name }}
              <el-tag size="small" effect="light" :type="reviewType(a.status)">{{ reviewLabel(a.status) }}</el-tag>
            </div>
            <div class="ach-meta">
              <span class="chip">{{ catLabel(a.category) }}</span>
              <span v-if="a.projectName" class="dim ellipsis">{{ a.projectName }}</span>
              <span v-if="a.competitionName" class="chip">{{ a.competitionName }}</span>
              <span v-if="a.milestoneName" class="chip">{{ a.milestoneName }}</span>
              <span v-if="a.awardName" class="chip award">
                {{ a.awardLevel ? a.awardLevel + ' · ' : '' }}{{ a.awardName }}
              </span>
            </div>
            <div v-if="a.contributors && a.contributors.length" class="ach-contrib">
              贡献人:
              <span v-for="c in a.contributors" :key="c.userId" class="contrib-chip">
                {{ c.userName }}<template v-if="c.contribution">({{ c.contribution }})</template>
              </span>
            </div>
            <p class="ach-desc">{{ a.description || '暂无说明' }}</p>
            <div v-if="a.status === 'REJECTED' && a.reviewNote" class="ach-note">驳回原因:{{ a.reviewNote }}</div>
            <div class="ach-foot">
              <span class="dim">{{ a.uploaderName }} · {{ fmt(a.createTime) }}</span>
              <span class="dim" v-if="a.fileName">已下载 {{ a.downloadCount }} 次</span>
            </div>
          </div>
          <div class="ach-ops">
            <template v-if="isTeacherRole && a.status === 'PENDING'">
              <el-button size="small" type="success" plain :loading="reviewingId === a.id"
                @click="review(a, true)">通过</el-button>
              <el-button size="small" type="danger" plain :loading="reviewingId === a.id"
                @click="review(a, false)">驳回</el-button>
            </template>
            <el-button v-if="a.filePath && !isAdminRole" size="small" type="primary" plain @click="download(a)">下载</el-button>
            <el-button v-if="canDelete(a)" size="small" type="danger" plain link @click="remove(a)">删除</el-button>
            <el-button v-if="!isAdminRole" size="small" plain link class="report-link" @click="openReport(a)">举报</el-button>
            <span v-if="isAdminRole" class="dim">仅查看</span>
          </div>
        </article>

        <EmptyState v-if="!loading && !list.length" title="暂无成果"
          :description="isAdminRole ? '当前筛选条件下平台还没有成果记录。' : '项目推进到一定阶段后,把需求文档、源代码或获奖证明上传到这里,方便团队与指导教师查阅。'"
          icon="Files">
          <template v-if="!isAdminRole" #action>
            <el-button type="primary" @click="openCreate">{{ isTeacherRole ? '上传第一份示例模板' : '上传第一项成果' }}</el-button>
          </template>
        </EmptyState>
      </div>
    </el-card>

    <!-- 上传 -->
    <el-dialog v-model="dialog" :title="isTeacherRole ? '上传示例模板' : '上传成果'" width="560px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="92px">
        <el-form-item label="成果名称" prop="name">
          <el-input v-model="form.name" placeholder="如:需求规格说明书 v1.2" maxlength="200" show-word-limit />
        </el-form-item>
        <el-alert v-if="isTeacherRole" type="info" :closable="false" show-icon class="tpl-tip"
          title="示例模板会展示给你指导的团队,供他们在成果中心参考与下载,无需审核。" />
        <el-form-item v-else label="成果分类" prop="category">
          <el-radio-group v-model="form.category">
            <el-radio-button v-for="c in uploadCategories" :key="c.value" :value="c.value">{{ c.label }}</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="!isTeacherRole" label="关联项目">
          <el-select v-model="form.projectId" placeholder="可选,关联到具体项目" clearable filterable
            style="width:100%" @change="onProjectChange">
            <el-option v-for="p in projects" :key="p.id" :label="p.name" :value="p.id" />
          </el-select>
        </el-form-item>
        <template v-if="!isTeacherRole">
          <el-form-item label="关联竞赛">
            <el-select v-model="form.competitionId" placeholder="可选,默认取项目所属竞赛" clearable filterable style="width:100%">
              <el-option v-for="c in competitions" :key="c.id" :label="c.name" :value="c.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="关联里程碑">
            <el-select v-model="form.milestoneId" placeholder="先选择关联项目" clearable style="width:100%"
              :disabled="!form.projectId">
              <el-option v-for="m in milestones" :key="m.id" :label="m.name" :value="m.id" />
            </el-select>
          </el-form-item>
          <template v-if="form.category === 'AWARD'">
            <el-form-item label="获奖级别">
              <el-select v-model="form.awardLevel" clearable placeholder="选择获奖级别" style="width:100%">
                <el-option v-for="l in awardLevels" :key="l" :label="l" :value="l" />
              </el-select>
            </el-form-item>
            <el-form-item label="奖项名称">
              <el-input v-model="form.awardName" maxlength="200" placeholder="如:省级一等奖" />
            </el-form-item>
            <el-form-item label="证书编号">
              <el-input v-model="form.certificateNo" maxlength="100" />
            </el-form-item>
            <el-form-item label="获奖日期">
              <el-date-picker v-model="form.awardDate" type="date" value-format="YYYY-MM-DD" style="width:100%" />
            </el-form-item>
          </template>
          <el-form-item label="贡献人">
            <el-select v-model="form.contributorIds" multiple filterable placeholder="选择参与该成果的项目成员"
              style="width:100%" :disabled="!form.projectId">
              <el-option v-for="m in members" :key="m.userId" :label="m.realName" :value="m.userId" />
            </el-select>
          </el-form-item>
          <el-form-item v-if="form.contributorIds.length" label="贡献说明">
            <el-input v-model="form.contribution" maxlength="200" placeholder="如:方案设计、前端开发、数据分析" />
          </el-form-item>
        </template>
        <el-form-item label="成果说明" prop="description">
          <el-input v-model="form.description" type="textarea" :rows="3" maxlength="2000" show-word-limit
            :placeholder="isTeacherRole ? '模板用途、适用场景、填写要点等' : '版本、包含内容、使用说明等'" />
        </el-form-item>
        <el-form-item label="附件">
          <el-upload drag :auto-upload="false" :limit="1" :on-change="onFileChange" :on-remove="() => { file = null }">
            <el-icon :size="26"><UploadFilled /></el-icon>
            <div class="el-upload__text">将文件拖到此处,或<em>点击选择</em></div>
            <template #tip>
              <div class="el-upload__tip">单个文件不超过 20MB</div>
            </template>
          </el-upload>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">提交</el-button>
      </template>
    </el-dialog>
    <ReportDialog v-model="reportVisible" :target="reportTarget" />
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '../components/PageHeader.vue'
import StatTile from '../components/StatTile.vue'
import EmptyState from '../components/EmptyState.vue'
import ReportDialog from '../components/ReportDialog.vue'
import {
  getAchievements, getMyAchievements, createAchievement, uploadAchievementFile,
  deleteAchievement, downloadAchievement, getProjects, reviewAchievement,
  getMilestones, getTeamMembers, getCompetitions,
} from '../api'
import { useAuthStore } from '../store/auth'

const auth = useAuthStore()
const categories = [
  { value: 'DOCUMENT', label: '文档' },
  { value: 'CODE', label: '源码' },
  { value: 'DATA', label: '数据集' },
  { value: 'AWARD', label: '获奖证明' },
  { value: 'TEMPLATE', label: '示例模板' },
  { value: 'OTHER', label: '其他' },
]
// 学生上传时不提供「示例模板」分类,该分类仅由指导教师上传
const uploadCategories = categories.filter(c => c.value !== 'TEMPLATE')

const list = ref([])
const projects = ref([])
const milestones = ref([])
const members = ref([])
const competitions = ref([])
const awardLevels = ['国家级', '省级', '市级', '校级', '其他']
const loading = ref(false)
const dialog = ref(false)
const saving = ref(false)
const scope = ref('all')
const category = ref('')
const reviewStatus = ref('')
const reviewingId = ref(null)
const file = ref(null)
const formRef = ref()
const form = reactive({
  name: '', category: 'DOCUMENT', description: '', projectId: null,
  competitionId: null, milestoneId: null,
  awardLevel: '', awardName: '', certificateNo: '', awardDate: null,
  contributorIds: [], contribution: '',
})
const rules = {
  name: [{ required: true, message: '请输入成果名称', trigger: 'blur' }],
  category: [{ required: true, message: '请选择分类', trigger: 'change' }],
}

const catLabel = c => categories.find(x => x.value === c)?.label || c
const iconOf = c => ({ DOCUMENT: 'Document', CODE: 'Cpu', DATA: 'Coin', AWARD: 'Medal', TEMPLATE: 'Files', OTHER: 'Box' }[c] || 'Box')
const fmt = v => (v ? String(v).replace('T', ' ').slice(0, 10) : '')
const reviewLabel = s => ({ PENDING: '待审核', APPROVED: '已通过', REJECTED: '已驳回' }[s] || '待审核')
const reviewType = s => ({ PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger' }[s] || 'info')
const isStudent = computed(() => ['STUDENT', 'LEADER'].includes(auth.user?.role))
const isTeacherRole = computed(() => auth.user?.role === 'TEACHER')
const isAdminRole = computed(() => auth.user?.role === 'ADMIN')
const pageSubtitle = computed(() => {
  if (isAdminRole.value) return '查看平台全部成果及审核状态'
  if (isTeacherRole.value) return '上传示例模板供指导团队参考,并归档指导团队的成果'
  return '项目产出物的统一归档:文档、源码、数据集与获奖证明'
})

const statTiles = computed(() => [
  { label: '成果总数', value: list.value.length, icon: 'Files', tone: 'brand' },
  { label: '已上传附件', value: list.value.filter(a => a.filePath).length, icon: 'Paperclip', tone: 'green' },
  { label: '文档 / 报告', value: list.value.filter(a => a.category === 'DOCUMENT').length, icon: 'Document', tone: 'grey' },
  { label: '获奖成果', value: list.value.filter(a => a.category === 'AWARD').length, icon: 'Medal', tone: 'amber' },
])

const canDelete = a => a.uploaderId === auth.user?.id || isTeacherRole.value

const reportVisible = ref(false)
const reportTarget = ref({ type: 'ACHIEVEMENT', id: null, name: '' })
const openReport = a => {
  reportTarget.value = { type: 'ACHIEVEMENT', id: a.id, name: a.name || '该成果' }
  reportVisible.value = true
}

const load = async () => {
  loading.value = true
  try {
    const params = { pageNum: 1, pageSize: 100 }
    if (reviewStatus.value) params.status = reviewStatus.value
    const { data } = scope.value === 'mine' ? await getMyAchievements({ pageNum: 1, pageSize: 100 }) : await getAchievements(params)
    let rows = data.list || []
    if (scope.value === 'mine' && reviewStatus.value) rows = rows.filter(a => a.status === reviewStatus.value)
    if (scope.value === 'templates') rows = rows.filter(a => a.category === 'TEMPLATE')
    if (category.value) rows = rows.filter(a => a.category === category.value)
    list.value = rows
  } catch { /* 拦截器已提示 */ } finally {
    loading.value = false
  }
}

const loadProjects = async () => {
  try {
    const { data } = await getProjects({ pageNum: 1, pageSize: 100 })
    projects.value = data.list || []
  } catch { /* 忽略 */ }
  try {
    const { data } = await getCompetitions()
    competitions.value = (data || []).filter(c => c.status !== 'OFFLINE')
  } catch { /* 忽略 */ }
}

/** 选择项目后联动加载里程碑与团队成员 */
const onProjectChange = async projectId => {
  form.milestoneId = null
  form.contributorIds = []
  milestones.value = []
  members.value = []
  const project = projects.value.find(p => p.id === projectId)
  if (project?.competitionId) {
    form.competitionId = project.competitionId
  }
  if (!projectId) return
  try {
    const { data } = await getMilestones(projectId)
    milestones.value = data || []
  } catch { /* 忽略 */ }
  if (project?.teamId) {
    try {
      const { data } = await getTeamMembers(project.teamId)
      members.value = data || []
    } catch { /* 忽略 */ }
  }
}

const openCreate = () => {
  Object.assign(form, {
    name: '', category: isTeacherRole.value ? 'TEMPLATE' : 'DOCUMENT', description: '', projectId: null,
    competitionId: null, milestoneId: null,
    awardLevel: '', awardName: '', certificateNo: '', awardDate: null,
    contributorIds: [], contribution: '',
  })
  milestones.value = []
  members.value = []
  file.value = null
  dialog.value = true
}

const onFileChange = f => { file.value = f.raw }

const save = () => {
  formRef.value.validate(async valid => {
    if (!valid) return
    saving.value = true
    try {
      const award = form.category === 'AWARD'
        ? {
            awardLevel: form.awardLevel || null,
            awardName: form.awardName || null,
            certificateNo: form.certificateNo || null,
            awardDate: form.awardDate || null,
          }
        : {}
      const payload = {
        name: form.name,
        category: form.category,
        description: form.description,
        projectId: form.projectId,
        competitionId: form.competitionId,
        milestoneId: form.milestoneId,
        ...award,
        contributors: form.projectId
          ? form.contributorIds.map(id => ({ userId: id, contribution: form.contribution || null }))
          : [],
      }
      const { data } = await createAchievement(payload)
      if (file.value) {
        await uploadAchievementFile(data.id, file.value)
      }
      ElMessage.success(form.category === 'TEMPLATE' ? '示例模板已上传' : '成果已提交')
      dialog.value = false
      load()
    } catch { /* 拦截器已提示 */ } finally {
      saving.value = false
    }
  })
}

const download = async a => {
  try {
    const blob = await downloadAchievement(a.id)
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = a.fileName || 'attachment'
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    URL.revokeObjectURL(url)
    ElMessage.success('已开始下载')
  } catch { ElMessage.error('下载失败') }
}

const remove = async a => {
  try {
    await ElMessageBox.confirm(`确定删除成果「${a.name}」吗?附件也会一并删除。`, '删除确认', { type: 'warning' })
  } catch { return }
  try {
    await deleteAchievement(a.id)
    ElMessage.success('成果已删除')
    load()
  } catch { /* 拦截器已提示 */ }
}

const review = (a, approved) => {
  const doReview = async note => {
    reviewingId.value = a.id
    try {
      await reviewAchievement(a.id, { approved, note })
      ElMessage.success(approved ? '已通过审核' : '已驳回')
      load()
    } catch { /* 拦截器已提示 */ } finally {
      reviewingId.value = null
    }
  }
  if (approved) {
    ElMessageBox.confirm(`通过成果「${a.name}」的审核?`, '审核通过', { type: 'success' })
      .then(() => doReview(null)).catch(() => {})
  } else {
    ElMessageBox.prompt('请填写驳回原因', '驳回成果', {
      inputType: 'textarea',
      inputPlaceholder: '说明需要补充或修改的内容',
      inputValidator: v => (v && v.trim() ? true : '驳回原因不能为空'),
    }).then(({ value }) => doReview(value.trim())).catch(() => {})
  }
}

onMounted(() => {
  load()
  loadProjects()
})
</script>

<style scoped>
.stats { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; margin-bottom: 16px; }
.filters { display: flex; align-items: center; gap: 10px; }
.tpl-tip { margin-bottom: 16px; }

.grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(320px, 1fr)); gap: 14px; }
.ach {
  display: flex; gap: 12px; padding: 16px;
  border: 1px solid var(--line); border-radius: var(--radius-lg); background: var(--card);
  box-shadow: var(--shadow-1);
}
.ach-icon {
  width: 42px; height: 42px; border-radius: 12px; flex-shrink: 0;
  display: flex; align-items: center; justify-content: center;
  background: var(--brand-50); color: var(--brand-700);
}
.ach-icon.code { background: #eaf0fb; color: #3a6ea5; }
.ach-icon.data { background: #eef4ff; color: #4b7fbd; }
.ach-icon.award { background: var(--accent-soft); color: #b4700c; }
.ach-icon.other { background: #eef1f0; color: var(--ink-2); }
.ach-body { flex: 1; min-width: 0; }
.ach-title { font-size: 14.5px; font-weight: 600; color: var(--ink); display: flex; align-items: center; gap: 8px; }
.ach-note {
  margin-top: 8px; padding: 6px 9px; border-radius: 6px; font-size: 12px; line-height: 1.6;
  background: #fdf2f2; color: #b4453f;
}
.ach-meta { display: flex; align-items: center; gap: 8px; margin-top: 6px; font-size: 12px; flex-wrap: wrap; }
.ach-meta .chip.award { background: var(--accent-soft); color: var(--accent-strong); }
.ach-contrib { margin-top: 6px; font-size: 11.5px; color: var(--ink-2); display: flex; gap: 6px; flex-wrap: wrap; }
.contrib-chip {
  padding: 1px 8px; border-radius: 999px; background: var(--brand-50); color: var(--brand-700);
}
.ach-desc {
  margin-top: 8px; font-size: 12.5px; color: var(--ink-2); line-height: 1.7;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
}
.ach-foot { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-top: 10px; font-size: 11.5px; }
.ach-ops { display: flex; flex-direction: column; gap: 6px; align-items: flex-end; flex-shrink: 0; }

@media (max-width: 860px) {
  .stats { grid-template-columns: repeat(2, 1fr); }
}
</style>
