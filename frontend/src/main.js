import { createApp } from 'vue'
import { createPinia } from 'pinia'
import 'element-plus/dist/index.css'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import App from './App.vue'
import router from './router'
import PageHeader from './components/PageHeader.vue'
import StatTile from './components/StatTile.vue'
import EmptyState from './components/EmptyState.vue'

const app = createApp(App)
app.use(createPinia())
app.use(router)
// Element Plus 组件由 unplugin-vue-components 按需注册,这里只保留图标全局注册
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}
// 通用组件全局注册,页面中直接使用
app.component('PageHeader', PageHeader)
app.component('StatTile', StatTile)
app.component('EmptyState', EmptyState)
app.mount('#app')
