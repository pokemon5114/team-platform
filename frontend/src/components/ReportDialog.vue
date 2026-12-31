<template>
  <el-dialog :model-value="modelValue" title="举报内容" width="480px"
    @update:model-value="v => emit('update:modelValue', v)" @closed="reset">
    <p class="report-target">举报对象:{{ target.name }}<span class="dim">({{ typeLabel }})</span></p>
    <el-form label-width="76px">
      <el-form-item label="举报原因" required>
        <el-select v-model="reason" placeholder="请选择举报原因" style="width:100%">
          <el-option v-for="r in reasons" :key="r" :label="r" :value="r" />
        </el-select>
      </el-form-item>
      <el-form-item label="补充说明">
        <el-input v-model="detail" type="textarea" :rows="4" maxlength="1000" show-word-limit
          placeholder="可以说明具体情况、时间或相关证据,便于管理员核实" />
      </el-form-item>
    </el-form>
    <p class="report-tip">提交后管理员会在「管理后台 → 举报审核」中处理,处理结果会通过站内通知告知你。</p>
    <template #footer>
      <el-button @click="emit('update:modelValue', false)">取消</el-button>
      <el-button type="primary" :loading="submitting" :disabled="!reason" @click="submit">提交举报</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { createReport } from '../api'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  /** { type: 'TEAM'|'PROJECT'|'ACHIEVEMENT'|'RECRUITMENT', id, name } */
  target: { type: Object, default: () => ({}) },
})
const emit = defineEmits(['update:modelValue', 'submitted'])

const reasons = ['虚假信息', '抄袭或侵权', '违规内容', '恶意骚扰', '其他问题']
const reason = ref('')
const detail = ref('')
const submitting = ref(false)

const typeLabel = computed(() => ({
  TEAM: '团队', PROJECT: '项目', ACHIEVEMENT: '成果', RECRUITMENT: '招募岗位',
}[props.target.type] || '内容'))

const reset = () => {
  reason.value = ''
  detail.value = ''
}

const submit = async () => {
  if (!props.target.id) return
  submitting.value = true
  try {
    await createReport({
      targetType: props.target.type,
      targetId: String(props.target.id),
      targetName: props.target.name || '',
      reason: reason.value,
      detail: detail.value,
    })
    ElMessage.success('举报已提交,管理员会尽快处理')
    emit('update:modelValue', false)
    emit('submitted')
  } catch { /* 拦截器已提示 */ } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.report-target { margin: 0 0 14px; font-size: 13px; color: var(--ink); }
.report-target .dim { color: var(--ink-3); margin-left: 4px; }
.report-tip { margin: 0; font-size: 12px; line-height: 1.7; color: var(--ink-3); }
</style>
