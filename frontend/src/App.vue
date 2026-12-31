<template>
  <el-config-provider :locale="zhCn">
    <router-view />
  </el-config-provider>
</template>

<script setup>
import zhCn from 'element-plus/es/locale/lang/zh-cn'
</script>

<style>
/* ============================================================
   设计令牌:雾森林 + 暖象牙 + 哑光金
   ============================================================ */
:root {
  --brand-900: #24372d;
  --brand-800: #30483a;
  --brand-700: #3e5a49;
  --brand-600: #506f5b;
  --brand-500: #66836f;
  --brand-400: #879f8d;
  --brand-300: #aabbae;
  --brand-100: #dde5de;
  --brand-50: #f0f4f0;
  --accent: #b59a61;
  --accent-strong: #77643d;
  --accent-soft: #f3ecde;
  --info: #78858d;
  --info-soft: #eff1f1;
  --clay: #9b796b;
  --clay-soft: #f3ece8;
  --success: #4f795d;
  --success-soft: #eaf1eb;
  --ink: #2b332d;
  --ink-2: #5e685f;
  --ink-3: #667169;
  --paper: #f4f1e8;
  --card: #fffefa;
  --line: #e2ddd1;
  --line-soft: #eeeae1;
  --radius-lg: 16px;
  --radius: 10px;
  --radius-sm: 8px;
  --shadow-1: 0 1px 2px rgba(36, 55, 45, 0.05), 0 3px 8px rgba(36, 55, 45, 0.06);
  --shadow-2: 0 11px 30px rgba(36, 55, 45, 0.12);
  --shadow-3: 0 20px 46px rgba(36, 55, 45, 0.16);
  --shadow-color: 0 12px 30px rgba(80, 111, 91, 0.15);
  --ease-out: cubic-bezier(0.22, 0.61, 0.36, 1);
  --ease-spring: cubic-bezier(0.2, 0.8, 0.2, 1.18);
  --motion-fast: 160ms;
  --motion-base: 240ms;

  /* Element Plus 主题接管 */
  --el-color-primary: #506f5b;
  --el-color-primary-dark-2: #3e5a49;
  --el-color-primary-light-3: #7f9586;
  --el-color-primary-light-5: #a1b1a5;
  --el-color-primary-light-7: #c6d0c8;
  --el-color-primary-light-8: #d9e0da;
  --el-color-primary-light-9: #edf1ed;
  --el-border-radius-base: 8px;
  --el-text-color-primary: #2b332d;
  --el-text-color-regular: #465047;
  --el-text-color-secondary: #5e685f;
  --el-text-color-placeholder: #6b756d;
  --el-border-color: #e2ddd1;
  --el-border-color-light: #e9e4da;
  --el-fill-color-light: #f4f2ec;
}

* { margin: 0; padding: 0; box-sizing: border-box; }
html, body, #app { height: 100%; }
body {
  font-family: 'PingFang SC', 'Hiragino Sans GB', 'Microsoft YaHei', 'Helvetica Neue', Arial, sans-serif;
  background:
    radial-gradient(circle at 10% 0%, rgba(135, 159, 141, 0.15), transparent 26rem),
    radial-gradient(circle at 100% 100%, rgba(181, 154, 97, 0.08), transparent 28rem),
    var(--paper);
  color: var(--ink);
  -webkit-font-smoothing: antialiased;
}

/* ============ 卡片基座 ============ */
.page-card {
  position: relative;
  margin-bottom: 16px;
  border-radius: var(--radius-lg);
  border-color: var(--line);
  box-shadow: var(--shadow-1);
  transition: border-color var(--motion-base) ease, box-shadow var(--motion-base) ease;
}
.page-card::before {
  content: '';
  position: absolute;
  top: 0; left: 18px; right: 18px; height: 2px;
  border-radius: 0 0 999px 999px;
  background: linear-gradient(90deg, transparent, var(--brand-400), var(--accent), transparent);
  opacity: 0;
  transform: scaleX(0.45);
  transition: opacity var(--motion-base) ease, transform var(--motion-base) var(--ease-out);
  pointer-events: none;
  z-index: 1;
}
.page-card:hover {
  border-color: color-mix(in srgb, var(--brand-300) 58%, var(--line));
  box-shadow: 0 7px 24px rgba(36, 55, 45, 0.09);
}
.page-card:hover::before {
  opacity: 0.8;
  transform: scaleX(1);
}
.page-card .el-card__header {
  border-bottom-color: var(--line);
  font-weight: 600;
  color: var(--ink);
  padding: 15px 20px;
}
.page-card .el-card__body { padding: 18px 20px; }

/* ============ 列表页通用布局 ============ */
.filter-toolbar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}
.toolbar-spacer { flex: 1; min-width: 16px; }
.filter-input { width: 260px; }
.filter-select { width: 140px; }
.result-count { font-size: 13px; color: var(--ink-3); white-space: nowrap; }
.result-count b { margin: 0 2px; color: var(--brand-600); font-size: 15px; }
.content-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 16px;
}
.pagination-bar { display: flex; justify-content: center; margin-top: 20px; }

@media (max-width: 720px) {
  .filter-toolbar { align-items: stretch; }
  .filter-input, .filter-select { width: 100%; }
  .toolbar-spacer { display: none; }
  .result-count { width: 100%; }
  .content-grid { grid-template-columns: 1fr; }
}

/* ============ Element Plus 精细化 ============ */
.el-button {
  font-weight: 500;
  transition: transform var(--motion-fast) var(--ease-out), box-shadow var(--motion-fast) ease,
    background-color var(--motion-fast) ease, border-color var(--motion-fast) ease, color var(--motion-fast) ease;
}
.el-button--primary:not(.is-plain):not(.is-link) {
  border-color: var(--brand-600);
  background: linear-gradient(135deg, var(--brand-600), var(--brand-500));
  box-shadow: 0 4px 12px rgba(80, 111, 91, 0.22);
}
.el-button--primary:not(.is-plain):not(.is-link):not(.is-disabled):hover {
  transform: translateY(-1px);
  background: linear-gradient(135deg, var(--brand-500), var(--brand-400));
  border-color: var(--brand-500);
  box-shadow: 0 8px 18px rgba(80, 111, 91, 0.27);
}
/* link 主色按钮保持透明底,只让文字变色,避免被渐变背景盖住文字 */
.el-button--primary.is-link {
  border-color: transparent;
  background: transparent;
  color: var(--brand-600);
  box-shadow: none;
}
.el-button--primary.is-link:not(.is-disabled):hover {
  border-color: transparent;
  background: var(--el-color-primary-light-9);
  color: var(--brand-500);
  box-shadow: none;
}
/* plain 主色按钮使用浅底深字,避免深色渐变背景与深色文字重叠导致文字不可读 */
.el-button--primary.is-plain {
  border-color: var(--el-color-primary-light-5);
  background: var(--el-color-primary-light-9);
  color: var(--brand-600);
  box-shadow: none;
}
.el-button--primary.is-plain:not(.is-disabled):hover {
  transform: translateY(-1px);
  border-color: var(--brand-500);
  background: var(--el-color-primary-light-8);
  color: var(--brand-600);
  box-shadow: 0 4px 12px rgba(80, 111, 91, 0.12);
}
.el-button:not(.is-disabled):active { transform: translateY(1px) scale(0.98); }
.el-button.is-plain:not(.is-disabled):hover { box-shadow: 0 4px 12px rgba(80, 111, 91, 0.09); }
.el-input__wrapper, .el-textarea__inner { box-shadow: 0 0 0 1px var(--line) inset; }
.el-input__wrapper {
  transition: box-shadow var(--motion-fast) ease, background-color var(--motion-fast) ease;
}
.el-input__wrapper:hover { box-shadow: 0 0 0 1px var(--brand-400) inset; background: #fbfefd; }
.el-input__wrapper.is-focus {
  box-shadow: 0 0 0 1px var(--brand-500) inset, 0 0 0 4px rgba(102, 131, 111, 0.13);
  background: #fff;
}
.el-dialog { border-radius: var(--radius-lg); box-shadow: var(--shadow-3); overflow: hidden; }
.el-dialog__header { margin-right: 0; padding: 18px 22px 14px; border-bottom: 1px solid var(--line-soft); }
.el-dialog__title { font-size: 16px; font-weight: 600; color: var(--ink); }
.el-dialog__body { padding: 20px 22px; }
.el-dialog__footer { padding: 12px 22px 18px; border-top: 1px solid var(--line-soft); }
.el-table { --el-table-header-bg-color: #f6f9f8; --el-table-header-text-color: #5a6b66; --el-table-border-color: var(--line-soft); }
.el-table th.el-table__cell { font-weight: 600; }
.el-table .el-table__cell { padding: 10px 0; }
.el-table__row > td.el-table__cell { transition: background-color var(--motion-fast) ease; }
.el-table__row:hover > td.el-table__cell { background: linear-gradient(90deg, var(--brand-50), #f8fbff) !important; }
.el-tag { border-radius: 6px; font-weight: 500; transition: transform var(--motion-fast) ease, filter var(--motion-fast) ease; }
.el-tag:hover { filter: saturate(1.08); transform: translateY(-1px); }
.el-tag--primary.el-tag--plain {
  --el-tag-text-color: var(--brand-700);
  --el-tag-border-color: var(--brand-100);
  --el-tag-bg-color: var(--brand-50);
}
.el-drawer { border-radius: var(--radius-lg) 0 0 var(--radius-lg); }
.el-drawer__header { margin-bottom: 12px; padding: 18px 20px 12px; border-bottom: 1px solid var(--line-soft); }
.el-popover.el-popper { border-radius: var(--radius); box-shadow: var(--shadow-2); }
.el-pagination { --el-pagination-button-bg-color: transparent; }
.el-empty__description { color: var(--ink-3); }
.el-descriptions__label { color: var(--ink-2); font-weight: 500; }
.el-tabs__item { font-weight: 500; }
.el-tabs__active-bar { height: 3px; border-radius: 3px; }
.el-tabs__active-bar { background: linear-gradient(90deg, var(--brand-500), var(--accent)); }
.el-steps .el-step__title { font-size: 13px; }
.el-message { border-radius: var(--radius); box-shadow: var(--shadow-2); }
.el-notification { border-radius: var(--radius); }

/* ============ 通用工具类 ============ */
.muted { color: var(--ink-2); }
.dim { color: var(--ink-3); }
.strong { font-weight: 600; color: var(--ink); }
.nowrap { white-space: nowrap; }
.ellipsis { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

.chip {
  display: inline-flex; align-items: center; gap: 4px;
  padding: 2px 10px; border-radius: 999px;
  background: var(--brand-50); color: var(--brand-700);
  font-size: 12px; line-height: 18px;
  border: 1px solid transparent;
  transition: transform var(--motion-fast) var(--ease-out), border-color var(--motion-fast) ease,
    background-color var(--motion-fast) ease;
}
.chip:hover { transform: translateY(-1px); border-color: var(--brand-100); background: #e4f5f1; }
.chip.amber { background: var(--accent-soft); color: var(--accent-strong); }
.chip.grey { background: #eef1f0; color: var(--ink-2); }
.chip.line { background: transparent; border: 1px solid var(--line); color: var(--ink-2); }

.card-head { display: flex; justify-content: space-between; align-items: center; gap: 12px; }
.card-title { font-weight: 600; color: var(--ink); display: flex; align-items: center; gap: 8px; }
.card-title::before {
  content: ''; width: 3px; height: 14px; border-radius: 2px;
  background: linear-gradient(180deg, var(--brand-500), var(--brand-700));
}

/* 页面进入动画 */
.fade-up { animation: fadeUp 0.38s var(--ease-out) both; }
@keyframes fadeUp { from { opacity: 0; transform: translateY(10px); } to { opacity: 1; transform: none; } }

/* 可悬浮卡片:统一的上浮反馈 */
.hoverable {
  transition: transform var(--motion-base) var(--ease-out), box-shadow var(--motion-base) ease,
    border-color var(--motion-base) ease, background-color var(--motion-base) ease;
}
.hoverable:hover {
  transform: translateY(-3px);
  box-shadow: var(--shadow-color);
  border-color: var(--brand-100);
}
.hoverable:active { transform: translateY(-1px) scale(0.995); }

/* 页面过渡 */
.page-enter-active { transition: opacity var(--motion-base) ease, transform var(--motion-base) var(--ease-out); }
.page-enter-from { opacity: 0; transform: translateY(7px) scale(0.997); }
.page-leave-active { transition: opacity 0.1s ease; }
.page-leave-to { opacity: 0; }

/* 滚动条 */
::-webkit-scrollbar { width: 8px; height: 8px; }
::-webkit-scrollbar-thumb { background: #c7d6d1; border-radius: 4px; }
::-webkit-scrollbar-thumb:hover { background: #a9bfb9; }
::-webkit-scrollbar-track { background: transparent; }

:focus-visible { outline: 2px solid var(--brand-500); outline-offset: 3px; }

::selection { background: var(--brand-100); color: var(--brand-900); }

@media (prefers-reduced-motion: reduce) {
  *, *::before, *::after { animation: none !important; transition: none !important; }
}
</style>
