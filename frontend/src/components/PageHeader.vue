<template>
  <div class="page-header">
    <div class="ph-main">
      <div class="ph-icon" v-if="iconComp">
        <el-icon :size="20"><component :is="iconComp" /></el-icon>
      </div>
      <div class="ph-text">
        <h2>{{ title }}</h2>
        <p v-if="subtitle">{{ subtitle }}</p>
      </div>
    </div>
    <div class="ph-actions">
      <slot name="actions" />
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import * as ElementPlusIcons from '@element-plus/icons-vue'

const props = defineProps({
  title: { type: String, required: true },
  subtitle: { type: String, default: '' },
  icon: { type: [Object, String], default: null },
})

/** icon 支持直接传组件,也可传 Element Plus 图标名 */
const iconComp = computed(() => {
  if (!props.icon) return null
  if (typeof props.icon === 'string') return ElementPlusIcons[props.icon] || null
  return props.icon
})
</script>

<style scoped>
.page-header {
  position: relative;
  display: flex; align-items: center; justify-content: space-between; gap: 20px;
  padding: 4px 2px 16px; margin-bottom: 16px;
  border-bottom: 1px solid var(--line);
}
.page-header::after {
  content: ''; position: absolute; left: 2px; bottom: -1px; width: 68px; height: 2px;
  border-radius: 999px; background: linear-gradient(90deg, var(--brand-500), var(--accent));
}
.ph-main { display: flex; align-items: center; gap: 14px; min-width: 0; }
.ph-icon {
  width: 38px; height: 38px; border-radius: 10px; flex-shrink: 0;
  display: flex; align-items: center; justify-content: center;
  background: linear-gradient(145deg, var(--brand-50), var(--accent-soft)); color: var(--brand-700);
  border: 1px solid rgba(115, 201, 191, 0.32);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.8), 0 5px 14px rgba(80, 111, 91, 0.08);
  transition: transform var(--motion-base) var(--ease-spring), color var(--motion-fast) ease;
}
.page-header:hover .ph-icon { transform: rotate(-4deg) scale(1.04); color: var(--accent-strong); }
.ph-text h2 { font-size: 20px; font-weight: 700; color: var(--ink); letter-spacing: 0.2px; }
.ph-text p { margin-top: 4px; font-size: 13px; color: var(--ink-2); }
.ph-actions { display: flex; align-items: center; gap: 10px; flex-shrink: 0; }

@media (max-width: 720px) {
  .page-header { flex-direction: column; align-items: stretch; padding: 2px 0 14px; }
  .ph-actions { justify-content: flex-start; flex-wrap: wrap; }
}
</style>
