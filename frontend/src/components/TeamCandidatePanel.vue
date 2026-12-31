<template>
  <el-row :gutter="16" class="candidate-row">
    <el-col :span="24">
      <el-card class="page-card candidate-card">
        <template #header>
          <div class="card-head">
            <span class="candidate-title">
              智能候选人推荐
              <el-tooltip placement="top"
                content="匹配分=技能50%+方向20%+时间15%+竞赛类型15%；综合分=0.6×匹配分+0.4×该岗位最新测评成绩">
                <span class="score-help">?</span>
              </el-tooltip>
            </span>
            <el-select :model-value="modelValue" size="small" style="width: 160px"
              @update:model-value="onSelect">
              <el-option label="全部开放岗位" :value="null" />
              <el-option v-for="r in openRecruitments" :key="r.id" :label="r.positionName" :value="r.id" />
            </el-select>
          </div>
        </template>
        <div class="cand-rule">
          匹配分 = 技能 50% + 方向 20% + 时间 15% + 类型 15%；综合分 = 0.6×匹配 + 0.4×最新测评
        </div>
        <div class="cand-filter-note">已自动过滤已加入其他团队、以及尚未填写技能标签的学生</div>
        <div class="cand-filter-note">「沟通」需先在上方选择具体岗位,便于双方就同一个岗位交流</div>
        <div v-if="loading" class="dim" style="padding:12px 0">正在匹配候选人…</div>
        <EmptyState v-else-if="!candidates.length" title="暂无可推荐候选人"
          description="待同学们完善技能标签和能力档案后再来看看。" icon="User" />
        <div v-for="c in candidates" :key="c.userId" class="cand">
          <el-progress type="circle" :percentage="Math.round(c.score)" :width="48" :stroke-width="5"
            :color="scoreColor(c.score)">
            <template #default><span class="cand-score">{{ c.score }}</span></template>
          </el-progress>
          <div class="cand-main">
            <div class="cand-name">
              <b>{{ c.realName }}</b>
              <span class="dim">{{ c.college || '未填写学院' }} · {{ c.grade ? c.grade + ' 级' : '年级未知' }}</span>
            </div>
            <div class="cand-tags">
              <el-tag v-for="t in c.tags.slice(0, 6)" :key="t" size="small" effect="plain"
                :type="c.matchedTags.includes(t) ? 'success' : 'info'">{{ t }}</el-tag>
            </div>
            <div class="cand-dims">
              <span>技能 {{ c.skillScore }}</span><span>方向 {{ c.directionScore }}</span>
              <span>时间 {{ c.timeScore }}</span><span>类型 {{ c.typeScore }}</span>
              <span class="dim">每周 {{ c.weeklyHours || 0 }}h</span>
              <span v-if="c.compositeScore != null" class="cand-composite">综合 {{ Math.round(c.compositeScore) }}</span>
              <span v-else-if="c.hasAssessment" class="dim">测评 {{ Math.round(c.assessmentScore || 0) }}</span>
              <span v-else class="dim">未测评</span>
            </div>
          </div>
          <div class="cand-actions">
            <el-button size="small" plain @click="$emit('chat', c)">沟通</el-button>
            <el-button size="small" type="primary" plain @click="$emit('invite', c)">邀请</el-button>
          </div>
        </div>
      </el-card>
    </el-col>
  </el-row>
</template>

<script setup>
defineProps({
  candidates: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  openRecruitments: { type: Array, default: () => [] },
  modelValue: { type: [Number, String], default: null },
})
const emit = defineEmits(['update:modelValue', 'change', 'invite', 'chat'])

const scoreColor = s => (s >= 75 ? '#66836f' : s >= 50 ? '#b59a61' : '#a89d91')

function onSelect(value) {
  emit('update:modelValue', value)
  emit('change')
}
</script>

<style scoped>
.candidate-card .card-head { gap: 10px; flex-wrap: wrap; }
.candidate-title { display: inline-flex; align-items: center; gap: 6px; }
.score-help {
  display: inline-flex; align-items: center; justify-content: center;
  width: 16px; height: 16px; border-radius: 50%; cursor: help;
  background: var(--brand-100); color: var(--brand-700);
  font-size: 11px; font-weight: 700; line-height: 1;
}
.cand-rule {
  margin: 6px 0 8px; padding: 7px 12px; border-radius: var(--radius-sm);
  background: var(--accent-soft); border: 1px solid rgba(181, 154, 97, 0.28);
  color: var(--brand-800); font-size: 12px; line-height: 1.6; overflow-wrap: anywhere;
}
.cand-filter-note {
  font-size: 12px; color: var(--ink-3); background: var(--brand-50);
  border: 1px dashed var(--brand-100); border-radius: var(--radius-sm);
  padding: 6px 10px; margin-bottom: 4px;
}
.cand {
  display: flex; align-items: center; gap: 12px; padding: 12px 4px;
  border-bottom: 1px dashed var(--line-soft);
}
.cand:last-child { border-bottom: none; }
.cand-score { font-size: 12px; font-weight: 700; color: var(--ink); }
.cand-main { flex: 1; min-width: 0; }
.cand-name { display: flex; align-items: baseline; gap: 8px; flex-wrap: wrap; }
.cand-name b { font-size: 13.5px; color: var(--ink); }
.cand-name .dim { font-size: 11.5px; }
.cand-tags { display: flex; gap: 5px; flex-wrap: wrap; margin: 6px 0 4px; }
.cand-dims { display: flex; gap: 10px; flex-wrap: wrap; font-size: 11.5px; color: var(--ink-2); }
.cand-composite { color: var(--brand-700); font-weight: 600; }
.cand-actions { display: flex; align-items: center; gap: 8px; flex-shrink: 0; }
.cand-actions :deep(.el-button + .el-button) { margin-left: 0; }
.candidate-card .card-head > span { flex: 1 1 auto; min-width: 0; }
</style>
