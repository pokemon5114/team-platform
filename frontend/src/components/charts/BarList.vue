<template>
  <div class="bar-list">
    <div v-if="!rows.length" class="bar-empty">暂无数据</div>
    <div v-for="(row, i) in rows" :key="row.label + i" class="bar-row">
      <div class="bar-head">
        <span class="bar-name">{{ labelOf(row.label) }}</span>
        <span class="bar-value">{{ row.value }}</span>
      </div>
      <div class="bar-track">
        <span class="bar-fill" :style="{ width: percent(row.value) + '%', background: color, animationDelay: i * 55 + 'ms' }" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  items: { type: Array, default: () => [] },
  labelMap: { type: Object, default: () => ({}) },
  color: { type: String, default: 'var(--brand-500)' },
})

const rows = computed(() => (props.items || []).filter(i => i && Number(i.value) > 0))
const max = computed(() => Math.max(1, ...rows.value.map(i => Number(i.value) || 0)))
const percent = value => Math.max(4, Math.round((Number(value) || 0) * 100 / max.value))
const labelOf = label => props.labelMap[label] || label || '未分类'
</script>

<style scoped>
.bar-list { display: flex; flex-direction: column; gap: 11px; padding-top: 2px; }
.bar-row { display: flex; flex-direction: column; gap: 5px; }
.bar-head { display: flex; justify-content: space-between; align-items: baseline; font-size: 12.5px; }
.bar-name { color: var(--ink-2); }
.bar-value { color: var(--ink); font-weight: 600; font-variant-numeric: tabular-nums; }
.bar-track { height: 7px; border-radius: 999px; background: var(--line-soft); overflow: hidden; }
.bar-fill {
  display: block; height: 100%; border-radius: inherit; transform-origin: left center;
  animation: barGrow 0.65s var(--ease-out) both;
}
@keyframes barGrow { from { transform: scaleX(0); } to { transform: scaleX(1); } }
.bar-empty { font-size: 12.5px; color: var(--ink-3); padding: 18px 0; text-align: center; }
</style>
