import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { getMyAssessments } from '../api'

/**
 * 申请前测评门槛:
 * - 页面加载时缓存一次「已提交测评」的岗位集合,避免每次点击都请求
 * - 未测评时提示「申请前先完成测评」,可选择去测评或退出
 */
export function useAssessmentGate() {
  const router = useRouter()
  const assessedIds = ref(new Set())
  const loaded = ref(false)

  async function load(force = false) {
    if (loaded.value && !force) {
      return
    }
    const { data } = await getMyAssessments()
    const ids = new Set()
    for (const item of data || []) {
      // 只认已提交的测评,作答中的记录不算完成
      if (item.status === 'SUBMITTED') {
        ids.add(String(item.recruitmentId))
      }
    }
    assessedIds.value = ids
    loaded.value = true
  }

  function hasAssessed(recruitmentId) {
    return assessedIds.value.has(String(recruitmentId))
  }

  /**
   * 必测岗位统一先经过测评门槛确认,再进入申请弹窗;
   * 选测、先申请后测岗位不强制,直接返回 true。
   */
  async function ensureAssessed(recruitment) {
    if (recruitment?.assessmentMode && recruitment.assessmentMode !== 'REQUIRED') {
      return true
    }
    await load()
    const done = hasAssessed(recruitment.id)
    try {
      if (done) {
        // 已完成测评的必测岗位:仍然先展示门槛确认,再进入申请
        await ElMessageBox.confirm(
          `「${recruitment.positionName}」为必测岗位,你已完成该岗位测评,可以继续提交申请。`,
          '必测岗位 · 测评已完成',
          { confirmButtonText: '继续申请', cancelButtonText: '退出', type: 'success' }
        )
        return true
      }
      await ElMessageBox.confirm(
        `想申请加入「${recruitment.positionName}」,需要先完成队长为这个岗位发布的测评。`,
        '申请前先完成测评',
        { confirmButtonText: '去测评', cancelButtonText: '退出', type: 'warning' }
      )
      router.push({ path: '/assessments', query: { recruitmentId: recruitment.id } })
    } catch (e) {
      // 用户选择退出,视为放弃本次申请
    }
    return false
  }

  return { assessedIds, load, hasAssessed, ensureAssessed }
}
