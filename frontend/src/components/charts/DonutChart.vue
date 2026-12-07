<template>
  <div class="donut-wrap">
    <svg viewBox="0 0 120 120" class="donut">
      <circle cx="60" cy="60" r="46" fill="none" stroke="var(--line-soft)" stroke-width="14" />
      <circle v-for="seg in segments" :key="seg.label" cx="60" cy="60" r="46" fill="none"
        :stroke="seg.color" stroke-width="14"
        :stroke-dasharray="`${seg.length} ${circumference - seg.length}`"
        :stroke-dashoffset="-seg.offset" transform="rotate(-90 60 60)" />
      <text x="60" y="57" text-anchor="middle" class="donut-total">{{ total }}</text>
      <text x="60" y="73" text-anchor="middle" class="donut-cap">总计</text>
    </svg>
    <div class="donut-legend">
      <div v-for="seg in segments" :key="'l-' + seg.label" class="legend-row">
        <i :style="{ background: seg.color }" />
        <span class="legend-name">{{ labelOf(seg.label) }}</span>
        <b>{{ seg.value }}</b>
      </div>
      <div v-if="!segments.length" class="legend-empty">暂无数据</div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  items: { type: Array, default: () => [] },
  labelMap: { type: Object, default: () => ({}) },
})

const palette = ['#506f5b', '#b59a61', '#7a8f9a', '#c47b6a', '#8aa67f', '#9b8cb5']
const radius = 46
const circumference = 2 * Math.PI * radius

const segments = computed(() => {
  const list = (props.items || []).filter(i => i && Number(i.value) > 0)
  const sum = list.reduce((acc, i) => acc + Number(i.value), 0)
  let offset = 0
  return list.map((item, index) => {
    const length = sum ? (Number(item.value) / sum) * circumference : 0
    const segment = {
      label: item.label,
      value: Number(item.value),
      color: palette[index % palette.length],
      length,
      offset,
    }
    offset += length
    return segment
  })
})

const total = computed(() => (props.items || []).reduce((acc, i) => acc + (Number(i.value) || 0), 0))
const labelOf = label => props.labelMap[label] || label || '未分类'
</script>

<style scoped>
.donut-wrap { display: flex; align-items: center; gap: 18px; }
.donut { width: 132px; height: 132px; flex-shrink: 0; }
.donut-total { font-size: 22px; font-weight: 700; fill: var(--ink); }
.donut-cap { font-size: 10px; fill: var(--ink-3); }
.donut-legend { flex: 1; display: flex; flex-direction: column; gap: 8px; min-width: 0; }
.legend-row { display: flex; align-items: center; gap: 8px; font-size: 12.5px; color: var(--ink-2); }
.legend-row i { width: 9px; height: 9px; border-radius: 3px; flex-shrink: 0; }
.legend-name { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.legend-row b { color: var(--ink); font-variant-numeric: tabular-nums; }
.legend-empty { font-size: 12px; color: var(--ink-3); }
</style>
