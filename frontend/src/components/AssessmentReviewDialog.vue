<template>
  <el-dialog v-model="visible" title="测评答题详情" width="760px" top="6vh" destroy-on-close>
    <div v-loading="loading" class="review-body">
      <template v-if="detail">
        <div class="review-head">
          <div class="review-title">
            <b>{{ detail.teamName }}</b>
            <span class="dim"> · {{ detail.positionName }}</span>
          </div>
          <div class="review-meta">
            <el-tag :type="scoreType(detail.score)" size="small" effect="light">得分 {{ detail.score }}</el-tag>
            <span>答对 {{ detail.correctCount }} / {{ objectiveCount }} 道客观题</span>
            <span v-if="textCount" class="dim">开放题 {{ textCount }} 题(不计自动分)</span>
            <span class="dim">{{ (detail.submitTime || '').replace('T', ' ') }}</span>
          </div>
        </div>

        <div v-for="(item, index) in detail.items" :key="item.questionId" class="q-item">
          <div class="q-head">
            <span class="q-no">{{ index + 1 }}</span>
            <span class="q-text">{{ item.question }}</span>
            <el-tag size="small" :type="item.type === 'TEXT' ? 'warning' : (item.correct ? 'success' : 'danger')"
              effect="light">
              {{ item.type === 'TEXT' ? '开放题' : (item.correct ? '答对' : '答错') }}
            </el-tag>
          </div>
          <div v-if="item.type === 'TEXT'" class="text-answer">
            <div class="text-answer-label">作答内容</div>
            <div class="text-answer-body">{{ item.chosenOption || '未作答' }}</div>
            <div v-if="item.explanation" class="explain">参考要点:{{ item.explanation }}</div>
          </div>
          <div v-else class="opts">
            <div v-for="(opt, oi) in item.options" :key="oi" class="opt"
              :class="{
                correct: letters[oi] === item.correctOption,
                wrong: letters[oi] === item.chosenOption && !item.correct,
              }">
              <span class="opt-letter">{{ letters[oi] }}</span>
              <span class="opt-text">{{ opt }}</span>
              <el-tag v-if="letters[oi] === item.correctOption" size="small" type="success" effect="light">正确答案</el-tag>
              <el-tag v-else-if="letters[oi] === item.chosenOption" size="small" type="danger" effect="light">你的选择</el-tag>
            </div>
            <div v-if="!item.chosenOption" class="dim unanswered">本题未作答</div>
          </div>
          <div v-if="item.explanation && item.type !== 'TEXT'" class="explain">解析:{{ item.explanation }}</div>
        </div>
      </template>
      <EmptyState v-else-if="!loading" title="暂无答题详情"
        description="该测评还没有可查看的作答记录。" icon="Document" />
    </div>
  </el-dialog>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { getAssessmentDetail } from '../api'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  assessmentId: { type: [Number, String], default: null },
})
const emit = defineEmits(['update:modelValue'])

const visible = computed({
  get: () => props.modelValue,
  set: value => emit('update:modelValue', value),
})
const letters = ['A', 'B', 'C', 'D']
const detail = ref(null)
const loading = ref(false)

const scoreType = s => (s >= 80 ? 'success' : s >= 60 ? 'warning' : 'info')
const objectiveCount = computed(() =>
  (detail.value?.items || []).filter(i => i.type !== 'TEXT').length)
const textCount = computed(() =>
  (detail.value?.items || []).filter(i => i.type === 'TEXT').length)

const load = async () => {
  if (!props.assessmentId) return
  loading.value = true
  detail.value = null
  try {
    const { data } = await getAssessmentDetail(props.assessmentId)
    detail.value = data
  } catch {
    detail.value = null
  } finally {
    loading.value = false
  }
}

watch(() => props.modelValue, value => {
  if (value) load()
})
</script>

<style scoped>
.review-body { min-height: 120px; }
.review-head {
  padding: 14px 16px; margin-bottom: 14px; border-radius: var(--radius);
  background: var(--brand-50); border: 1px solid var(--brand-100);
}
.review-title { font-size: 15px; color: var(--ink); }
.review-meta {
  display: flex; align-items: center; gap: 12px; flex-wrap: wrap;
  margin-top: 8px; font-size: 13px; color: var(--ink-2);
}
.q-item {
  padding: 14px 16px; margin-bottom: 12px; border-radius: var(--radius);
  border: 1px solid var(--line); background: var(--card);
}
.q-item:last-child { margin-bottom: 0; }
.q-head { display: flex; gap: 10px; align-items: flex-start; font-size: 14px; color: var(--ink); line-height: 1.7; }
.q-no {
  width: 22px; height: 22px; border-radius: 50%; flex-shrink: 0; margin-top: 1px;
  display: inline-flex; align-items: center; justify-content: center;
  background: var(--brand-50); color: var(--brand-700); font-size: 12px; font-weight: 600;
  border: 1px solid var(--brand-100);
}
.q-text { flex: 1; }
.opts { display: flex; flex-direction: column; gap: 8px; margin-top: 12px; padding-left: 32px; }
.opt {
  display: flex; align-items: center; gap: 10px; padding: 8px 12px;
  border-radius: var(--radius-sm); border: 1px solid var(--line);
  font-size: 13px; color: var(--ink-2); background: #fff;
}
.opt.correct { border-color: #95d6b0; background: #f2fbf6; color: #237a4c; }
.opt.wrong { border-color: #f0b4ae; background: #fdf4f3; color: #b03a2e; }
.opt-letter { font-weight: 600; }
.opt-text { flex: 1; }
.unanswered { padding-left: 32px; font-size: 12px; }
.text-answer { margin-top: 12px; padding-left: 32px; }
.text-answer-label { font-size: 12px; color: var(--ink-3); margin-bottom: 6px; }
.text-answer-body {
  padding: 10px 12px; border-radius: var(--radius-sm); font-size: 13px; line-height: 1.75;
  color: var(--ink-2); background: var(--brand-50); border: 1px solid var(--brand-100);
  white-space: pre-wrap; overflow-wrap: anywhere;
}
.text-answer .explain { margin-left: 0; }
.explain {
  margin: 10px 0 0 32px; padding: 8px 12px; font-size: 12px; line-height: 1.7;
  color: var(--ink-2); background: var(--brand-50); border-radius: var(--radius-sm);
}
</style>
