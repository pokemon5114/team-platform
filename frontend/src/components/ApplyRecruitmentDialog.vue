<template>
  <el-dialog :model-value="modelValue" destroy-on-close width="580px"
    :title="`申请「${recruitment?.positionName || ''}」`"
    @update:model-value="v => emit('update:modelValue', v)" @closed="onClosed">
    <div v-loading="eligLoading">
      <div v-if="eligibility" class="elig-panel">
        <div class="elig-metrics">
          <div class="metric">
            <span class="metric-label">匹配度</span>
            <b class="metric-value">{{ Math.round(eligibility.matchScore || 0) }}</b>
          </div>
          <div class="metric">
            <span class="metric-label">档案完整度</span>
            <b class="metric-value">{{ eligibility.profileCompleteness ?? 0 }}%</b>
          </div>
          <div class="metric">
            <span class="metric-label">技能覆盖率</span>
            <b class="metric-value">{{ Math.round((eligibility.skillCoverage || 0) * 100) }}%</b>
          </div>
          <div class="metric">
            <span class="metric-label">剩余名额</span>
            <b class="metric-value">{{ eligibility.remainingSlots ?? '-' }}</b>
          </div>
        </div>
        <div class="tag-row">
          <span class="tag-label">已具备</span>
          <template v-if="eligibility.matchedTags?.length">
            <el-tag v-for="t in eligibility.matchedTags" :key="t" size="small" type="success" effect="light">{{ t }}</el-tag>
          </template>
          <span v-else class="dim">暂无匹配标签</span>
        </div>
        <div class="tag-row">
          <span class="tag-label">缺少</span>
          <template v-if="eligibility.missingTags?.length">
            <el-tag v-for="t in eligibility.missingTags" :key="t" size="small" type="danger" effect="light">{{ t }}</el-tag>
          </template>
          <span v-else class="dim">无</span>
        </div>
        <el-alert v-if="eligibility.blockers?.length" type="error" :closable="false" show-icon
          title="暂不满足申请条件" class="elig-alert">
          <div v-for="b in eligibility.blockers" :key="b">{{ b }}</div>
        </el-alert>
        <el-alert v-if="eligibility.waitlistOnly" type="warning" :closable="false" show-icon
          title="该岗位名额已满,提交后将进入候补队列" class="elig-alert" />
        <el-alert v-if="recruitment?.assessmentMode === 'AFTER_APPLY'" type="info" :closable="false" show-icon
          title="该岗位支持先申请后测评:提交申请后,负责人审核通过前你需要完成岗位测评" class="elig-alert" />
        <el-alert v-else-if="recruitment?.assessmentMode === 'OPTIONAL'" type="info" :closable="false" show-icon
          title="该岗位测评为选测,不强制提交;完成测评可提高综合分与录取概率" class="elig-alert" />
      </div>

      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px" class="apply-form">
        <el-form-item label="申请说明" prop="selfIntro">
          <el-input v-model="form.selfIntro" type="textarea" :rows="3" maxlength="500" show-word-limit
            placeholder="介绍你的技能、项目经历与每周可投入时间" />
        </el-form-item>
        <el-form-item label="作品链接">
          <el-input v-model="form.portfolioUrl" placeholder="GitHub / 作品集 / 项目仓库地址(可选)" />
        </el-form-item>
        <el-form-item label="佐证附件">
          <el-upload ref="uploadRef" :auto-upload="false" :limit="1"
            :on-change="onEvidenceChange" :on-remove="onEvidenceRemove">
            <el-button plain>选择文件</el-button>
            <template #tip>
              <div class="el-upload__tip">可选,提交申请时一并上传</div>
            </template>
          </el-upload>
        </el-form-item>
      </el-form>
    </div>
    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button type="primary" :loading="applying"
        :disabled="!!eligibility && !eligibility.eligible" @click="onSubmit">
        {{ eligibility?.waitlistOnly ? '申请候补' : '提交申请' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { getApplicationEligibility, submitApplication, uploadApplicationEvidence } from '../api'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  recruitment: { type: Object, default: null },
})
const emit = defineEmits(['update:modelValue', 'submitted'])

const eligibility = ref(null)
const eligLoading = ref(false)
const applying = ref(false)
const formRef = ref()
const uploadRef = ref()
const form = reactive({ selfIntro: '', portfolioUrl: '' })
const rules = {
  selfIntro: [{ required: true, message: '请填写申请说明', trigger: 'blur' }],
}
let evidenceFile = null

const onEvidenceChange = f => { evidenceFile = f.raw }
const onEvidenceRemove = () => { evidenceFile = null }

const init = async () => {
  eligibility.value = null
  Object.assign(form, { selfIntro: '', portfolioUrl: '' })
  evidenceFile = null
  eligLoading.value = true
  try {
    const { data } = await getApplicationEligibility(props.recruitment.id)
    eligibility.value = data
  } catch { /* 拦截器已提示 */ } finally {
    eligLoading.value = false
  }
}

watch(() => props.modelValue, v => { if (v && props.recruitment) init() })

const close = () => emit('update:modelValue', false)
const onClosed = () => { evidenceFile = null }

const onSubmit = () => {
  formRef.value.validate(async valid => {
    if (!valid) return
    applying.value = true
    try {
      let attachmentName = null
      let attachmentPath = null
      if (evidenceFile) {
        const { data } = await uploadApplicationEvidence(evidenceFile)
        attachmentName = data?.attachmentName || data?.fileName || evidenceFile.name
        attachmentPath = data?.attachmentPath || data?.filePath || data?.path || data?.url || null
      }
      await submitApplication({
        recruitmentId: props.recruitment.id,
        selfIntro: form.selfIntro,
        portfolioUrl: form.portfolioUrl || null,
        attachmentName,
        attachmentPath,
      })
      ElMessage.success(eligibility.value?.waitlistOnly ? '已进入候补队列,名额空出后会自动递补' : '申请提交成功,等待负责人审核')
      close()
      emit('submitted')
    } catch { /* 拦截器已提示 */ } finally {
      applying.value = false
    }
  })
}
</script>

<style scoped>
.elig-panel {
  padding: 14px 16px; border-radius: var(--radius);
  background: var(--brand-50); border: 1px solid var(--brand-100);
}
.elig-metrics { display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px; margin-bottom: 12px; }
.metric {
  display: flex; flex-direction: column; gap: 2px; padding: 8px 10px;
  background: var(--card); border-radius: var(--radius-sm); border: 1px solid var(--line-soft);
}
.metric-label { font-size: 11px; color: var(--ink-3); }
.metric-value { font-size: 17px; color: var(--brand-700); }
.tag-row { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; margin-top: 8px; }
.tag-label { font-size: 12px; color: var(--ink-2); min-width: 42px; }
.elig-alert { margin-top: 12px; }
.apply-form { margin-top: 16px; }
</style>
