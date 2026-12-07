<template>
  <div class="closed-bar">
    <span class="closed-title">{{ title }}</span>
    <span class="closed-hint">{{ hint }}</span>
    <el-button link type="primary" @click="$emit('toggle')">{{ expanded ? '收起' : '展开查看' }}</el-button>
  </div>
</template>

<script setup>
/**
 * 已关闭内容折叠条:和竞赛中心的已截止竞赛保持一致
 * 由父组件控制展开状态与数据过滤
 */
defineProps({
  title: { type: String, required: true },
  hint: { type: String, default: '' },
  expanded: { type: Boolean, default: false },
})
defineEmits(['toggle'])
</script>

<style scoped>
.closed-bar {
  grid-column: 1 / -1;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 16px;
  background: var(--card);
  border: 1px dashed var(--line);
  border-radius: var(--radius-lg);
}
.closed-title { font-size: 13px; font-weight: 600; color: var(--ink-2); }
.closed-hint { flex: 1; font-size: 12px; color: var(--ink-3); }
</style>
