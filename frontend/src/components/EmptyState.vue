<template>
  <div class="empty-state">
    <div class="es-icon">
      <el-icon :size="26"><component :is="iconComp" /></el-icon>
    </div>
    <div class="es-title">{{ title }}</div>
    <div class="es-desc" v-if="description">{{ description }}</div>
    <div class="es-action" v-if="$slots.action"><slot name="action" /></div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import * as ElementPlusIcons from '@element-plus/icons-vue'

const props = defineProps({
  title: { type: String, default: '暂无数据' },
  description: { type: String, default: '' },
  icon: { type: [Object, String], default: 'Box' },
})

const iconComp = computed(() => {
  if (typeof props.icon === 'string') return ElementPlusIcons[props.icon] || ElementPlusIcons.Box
  return props.icon
})
</script>

<style scoped>
.empty-state {
  display: flex; flex-direction: column; align-items: center; justify-content: center;
  padding: 48px 20px; text-align: center;
}
.es-icon {
  width: 62px; height: 62px; border-radius: 20px; margin-bottom: 14px;
  display: flex; align-items: center; justify-content: center;
  background: linear-gradient(135deg, var(--brand-50), #e4f1ee);
  color: var(--brand-400);
}
.es-title { font-size: 15px; font-weight: 600; color: var(--ink-2); }
.es-desc { margin-top: 6px; font-size: 13px; color: var(--ink-3); max-width: 30em; line-height: 1.7; }
.es-action { margin-top: 16px; }
</style>
