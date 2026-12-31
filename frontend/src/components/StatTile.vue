<template>
  <component :is="to ? 'router-link' : 'div'" :to="to" class="stat-tile" :class="[`tone-${tone}`, { clickable: !!to }]">
    <span class="st-icon" v-if="iconComp">
      <el-icon :size="18"><component :is="iconComp" /></el-icon>
    </span>
    <span class="st-body">
      <span class="st-value">{{ value }}<em v-if="unit">{{ unit }}</em></span>
      <span class="st-label">{{ label }}</span>
    </span>
    <span class="st-hint" v-if="hint">{{ hint }}</span>
  </component>
</template>

<script setup>
import { computed } from 'vue'
import * as ElementPlusIcons from '@element-plus/icons-vue'

const props = defineProps({
  label: { type: String, required: true },
  value: { type: [Number, String], default: 0 },
  unit: { type: String, default: '' },
  hint: { type: String, default: '' },
  icon: { type: [Object, String], default: null },
  tone: { type: String, default: 'brand' },
  to: { type: [String, Object], default: null },
})

const iconComp = computed(() => {
  if (!props.icon) return null
  if (typeof props.icon === 'string') return ElementPlusIcons[props.icon] || null
  return props.icon
})
</script>

<style scoped>
.stat-tile {
  --tile-accent: var(--brand-500);
  position: relative; display: flex; align-items: center; gap: 12px;
  padding: 16px 18px; border-radius: var(--radius-lg);
  background: var(--card); border: 1px solid var(--line); box-shadow: var(--shadow-1);
  text-decoration: none; color: inherit; overflow: hidden;
  transition: transform var(--motion-base) var(--ease-out), box-shadow var(--motion-base) ease,
    border-color var(--motion-base) ease, background var(--motion-base) ease;
}
.stat-tile::after {
  content: ''; position: absolute; inset: 0 auto 0 0; width: 3px;
  background: var(--tile-accent); opacity: 0; transition: opacity var(--motion-fast) ease;
}
.stat-tile.clickable { cursor: pointer; }
.stat-tile.clickable:hover {
  transform: translateY(-3px); box-shadow: var(--shadow-color); border-color: var(--brand-100);
  background: linear-gradient(135deg, #fff 72%, color-mix(in srgb, var(--tile-accent) 7%, #fff));
}
.stat-tile.clickable:active { transform: translateY(-1px) scale(0.99); }
.stat-tile.clickable:hover::after { opacity: 1; }
.st-icon {
  width: 38px; height: 38px; border-radius: 11px; flex-shrink: 0;
  display: flex; align-items: center; justify-content: center;
  background: var(--brand-50); color: var(--brand-700);
  transition: transform var(--motion-base) var(--ease-spring), background var(--motion-fast) ease;
}
.stat-tile.clickable:hover .st-icon { transform: rotate(-5deg) scale(1.08); }
.st-body { display: flex; flex-direction: column; gap: 1px; min-width: 0; }
.st-value {
  font-size: 25px; font-weight: 700; color: var(--ink); line-height: 1.15;
  font-variant-numeric: tabular-nums;
}
.st-value em { font-size: 13px; font-style: normal; font-weight: 500; color: var(--ink-3); margin-left: 2px; }
.st-label { font-size: 12.5px; color: var(--ink-2); }
.st-hint { margin-left: auto; font-size: 11px; color: var(--ink-3); flex-shrink: 0; }

.tone-amber { --tile-accent: var(--accent); }
.tone-amber .st-icon { background: var(--accent-soft); color: var(--accent-strong); }
.tone-green { --tile-accent: var(--success); }
.tone-green .st-icon { background: var(--success-soft); color: var(--success); }
.tone-grey .st-icon { background: #eef1f0; color: var(--ink-2); }
.tone-grey::after { background: var(--ink-3); }
</style>
