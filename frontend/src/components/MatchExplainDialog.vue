<template>
  <el-dialog v-model="visible" title="为什么推荐给你" width="560px" class="exp-dialog">
    <div v-loading="loading" class="exp-body">
      <template v-if="data">
        <div class="exp-head">
          <div class="exp-head-main">
            <b>{{ data.positionName }}</b>
            <span class="dim">{{ data.teamName }}</span>
          </div>
          <div class="exp-scores">
            <div class="exp-score">
              <span class="exp-score-num">{{ Math.round(data.matchScore || 0) }}</span>
              <span class="exp-score-label">匹配度</span>
            </div>
            <div class="exp-score">
              <span class="exp-score-num accent">{{ Math.round(data.compositeScore || 0) }}</span>
              <span class="exp-score-label">综合分</span>
            </div>
          </div>
        </div>

        <div class="exp-section">
          <div class="exp-section-title">四维得分</div>
          <div v-for="d in data.dimensionNotes" :key="d.key" class="exp-dim">
            <div class="exp-dim-top">
              <span class="exp-dim-label">{{ d.label }}</span>
              <span class="exp-dim-score">{{ Math.round(d.score || 0) }} / {{ Math.round(d.maxScore || 0) }}</span>
            </div>
            <el-progress :percentage="dimPercent(d)" :stroke-width="6" :show-text="false" class="exp-bar" />
            <div class="exp-dim-desc">{{ d.description }}</div>
          </div>
        </div>

        <div v-if="data.matchedTags.length || data.missingTags.length" class="exp-section">
          <div class="exp-section-title">技能命中</div>
          <div class="exp-tags">
            <el-tag v-for="t in data.matchedTags" :key="t" size="small" type="success" effect="plain">{{ t }}</el-tag>
            <el-tag v-for="t in data.missingTags" :key="t" size="small" type="warning" effect="plain">{{ t }} · 待补</el-tag>
          </div>
          <div v-if="data.tagProficiencies.length" class="exp-prof">
            <span v-for="p in data.tagProficiencies" :key="p.tagName" class="exp-prof-item">
              {{ p.tagName }} · {{ p.proficiencyLabel }}
            </span>
          </div>
        </div>

        <div v-if="data.suggestions && data.suggestions.length" class="exp-section">
          <div class="exp-section-title">提升建议</div>
          <ul class="exp-suggestions">
            <li v-for="(s, i) in data.suggestions" :key="i">{{ s }}</li>
          </ul>
        </div>

        <div class="exp-foot-note">
          <el-icon><InfoFilled /></el-icon>
          匹配度 = 技能权重 × 技能分 + 方向权重 × 方向分 + 时间权重 × 时间分 + 类型权重 × 类型分;综合分 = 0.6×匹配度 + 0.4×测评成绩
        </div>
      </template>
    </div>
  </el-dialog>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { getMatchExplanation } from '../api'

const visible = ref(false)
const loading = ref(false)
const data = ref(null)
const recruitmentId = ref(null)

const open = id => {
  recruitmentId.value = id
  visible.value = true
  load()
}

const load = async () => {
  loading.value = true
  data.value = null
  try {
    const { data: res } = await getMatchExplanation(recruitmentId.value)
    data.value = res
  } catch { /* 拦截器已提示 */ } finally {
    loading.value = false
  }
}

// 维度得分是「该维度原始分 × 权重」,展示进度条时换算成占该维度满分的比例
const dimPercent = d => {
  const max = d.maxScore || 0
  if (!max) return 0
  return Math.min(100, Math.round((d.score || 0) * 100 / max))
}

watch(visible, v => { if (!v) data.value = null })

defineExpose({ open })
</script>

<style scoped>
.exp-body { min-height: 160px; }
.exp-head {
  display: flex; align-items: center; justify-content: space-between; gap: 14px;
  padding: 12px 14px; border-radius: var(--radius);
  background: var(--brand-50); border: 1px solid var(--brand-100);
}
.exp-head-main { display: flex; flex-direction: column; gap: 3px; min-width: 0; }
.exp-head-main b { font-size: 15px; color: var(--ink); }
.exp-head-main .dim { font-size: 12px; color: var(--ink-3); }
.exp-scores { display: flex; gap: 18px; flex-shrink: 0; }
.exp-score { display: flex; flex-direction: column; align-items: center; gap: 1px; }
.exp-score-num { font-size: 20px; font-weight: 700; color: var(--brand-600); line-height: 1.1; }
.exp-score-num.accent { color: var(--accent-strong); }
.exp-score-label { font-size: 11px; color: var(--ink-3); }

.exp-section { margin-top: 16px; }
.exp-section-title {
  font-size: 13px; font-weight: 600; color: var(--brand-700);
  padding-bottom: 6px; border-bottom: 1px dashed var(--line); margin-bottom: 10px;
}
.exp-dim { margin-bottom: 12px; }
.exp-dim-top { display: flex; align-items: baseline; justify-content: space-between; gap: 10px; }
.exp-dim-label { font-size: 12.5px; color: var(--ink); font-weight: 600; }
.exp-dim-score { font-size: 12px; color: var(--brand-600); font-weight: 600; }
.exp-bar { margin: 5px 0 4px; }
.exp-dim-desc { font-size: 11.5px; color: var(--ink-3); line-height: 1.6; }

.exp-tags { display: flex; gap: 6px; flex-wrap: wrap; }
.exp-prof { display: flex; gap: 10px; flex-wrap: wrap; margin-top: 8px; }
.exp-prof-item {
  font-size: 11.5px; color: var(--brand-700);
  background: var(--brand-50); border-radius: var(--radius-sm); padding: 2px 8px;
}
.exp-suggestions { margin: 0; padding-left: 18px; }
.exp-suggestions li { font-size: 12.5px; color: var(--ink-2); line-height: 1.8; }
.exp-foot-note {
  margin-top: 16px; padding: 8px 12px; border-radius: var(--radius-sm);
  background: var(--accent-soft); border: 1px solid rgba(181, 154, 97, 0.28);
  color: var(--accent-strong); font-size: 11.5px; line-height: 1.6;
  display: flex; gap: 6px; align-items: flex-start;
}
</style>
