<template>
  <div class="trend-chart" :style="{ height: height + 'px' }">
    <div class="trend-max">{{ maxValue }}</div>
    <svg class="trend-svg" viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true">
      <defs>
        <linearGradient :id="gradientId" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" :stop-color="color" stop-opacity="0.26" />
          <stop offset="100%" :stop-color="color" stop-opacity="0.02" />
        </linearGradient>
      </defs>
      <line v-for="g in [20, 40, 60, 80]" :key="g" x1="0" :y1="g" x2="100" :y2="g" class="grid" />
      <polygon :points="areaPoints" :fill="`url(#${gradientId})`" />
      <polyline :points="linePoints" fill="none" :stroke="color" stroke-width="2" vector-effect="non-scaling-stroke"
        stroke-linejoin="round" stroke-linecap="round" />
    </svg>
    <span v-for="(p, i) in positioned" :key="i" class="trend-dot"
      :style="{ left: p.x + '%', top: p.y + '%' }" :title="`${p.label}：${p.value}`" />
    <div v-if="!hasValue" class="trend-empty">{{ emptyText }}</div>
    <div class="trend-labels">
      <span v-for="(p, i) in points" :key="'l' + i" :class="{ hidden: !showLabel(i) }">{{ p.label }}</span>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  points: { type: Array, default: () => [] },
  height: { type: Number, default: 170 },
  color: { type: String, default: '#506f5b' },
  emptyText: { type: String, default: '近 30 天暂无申请' },
})

const gradientId = `trend-${Math.random().toString(36).slice(2, 8)}`
const maxValue = computed(() => Math.max(1, ...props.points.map(p => Number(p.value) || 0)))
const hasValue = computed(() => props.points.some(p => Number(p.value) > 0))

const positioned = computed(() => {
  const list = props.points
  const count = list.length
  return list.map((p, i) => ({
    label: p.label,
    value: p.value,
    x: count > 1 ? (i * 100) / (count - 1) : 50,
    y: 94 - ((Number(p.value) || 0) / maxValue.value) * 86,
  }))
})

const linePoints = computed(() => positioned.value.map(p => `${p.x},${p.y}`).join(' '))
const areaPoints = computed(() => `0,100 ${linePoints.value} 100,100`)

const labelStep = computed(() => Math.max(1, Math.ceil(props.points.length / 6)))
const showLabel = i => i === 0 || i === props.points.length - 1 || i % labelStep.value === 0
</script>

<style scoped>
.trend-chart { position: relative; padding: 6px 4px 22px; }
.trend-svg { position: absolute; inset: 0 0 22px; width: 100%; height: calc(100% - 22px); }
.grid { stroke: var(--line-soft); stroke-width: 1; vector-effect: non-scaling-stroke; stroke-dasharray: 3 4; }
.trend-dot {
  position: absolute; width: 7px; height: 7px; margin: -3.5px 0 0 -3.5px; border-radius: 50%;
  background: var(--card); border: 2px solid var(--brand-500); box-shadow: 0 1px 4px rgba(36, 55, 45, 0.18);
  transition: transform var(--motion-fast) var(--ease-out);
}
.trend-dot:hover { transform: scale(1.6); background: var(--accent); border-color: var(--accent-strong); }
.trend-max { position: absolute; top: 0; left: 2px; font-size: 11px; color: var(--ink-3); }
.trend-labels {
  position: absolute; left: 0; right: 0; bottom: 0; display: grid;
  grid-auto-flow: column; grid-auto-columns: 1fr; font-size: 11px; color: var(--ink-3);
}
.trend-labels span { text-align: center; white-space: nowrap; }
.trend-labels span.hidden { visibility: hidden; }
.trend-empty {
  position: absolute; inset: 0 0 22px; display: flex; align-items: center; justify-content: center;
  font-size: 12.5px; color: var(--ink-3); background: rgba(255, 254, 250, 0.55);
}
</style>
