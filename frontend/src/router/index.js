import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../store/auth'

const routes = [
  { path: '/login', name: 'Login', component: () => import('../views/Login.vue'), meta: { public: true } },
  { path: '/register', name: 'Register', component: () => import('../views/Register.vue'), meta: { public: true } },
  {
    path: '/',
    component: () => import('../layout/MainLayout.vue'),
    redirect: '/dashboard',
    children: [
      { path: 'dashboard', name: 'Dashboard', component: () => import('../views/Dashboard.vue'), meta: { title: '工作台' } },
      { path: 'teams', name: 'TeamList', component: () => import('../views/TeamList.vue'), meta: { title: '团队广场' } },
      { path: 'teams/:id', name: 'TeamDetail', component: () => import('../views/TeamDetail.vue'), meta: { title: '团队详情' } },
      { path: 'my-teams', name: 'MyTeams', component: () => import('../views/TeamList.vue'), meta: { title: '我的团队' } },
      { path: 'recruitments', name: 'RecruitmentList', component: () => import('../views/RecruitmentList.vue'), meta: { title: '招募大厅' } },
      { path: 'competitions', name: 'Competitions', component: () => import('../views/Competitions.vue'), meta: { title: '竞赛中心' } },
      { path: 'my-applications', name: 'MyApplications', component: () => import('../views/MyApplications.vue'), meta: { title: '我的申请/邀请', roles: ['STUDENT', 'LEADER', 'TEACHER'] } },
      { path: 'assessments', name: 'Assessment', component: () => import('../views/Assessment.vue'), meta: { title: '能力测评' } },
      { path: 'projects', name: 'ProjectList', component: () => import('../views/ProjectList.vue'), meta: { title: '项目管理' } },
      { path: 'projects/:id', name: 'ProjectDetail', component: () => import('../views/ProjectDetail.vue'), meta: { title: '项目详情' } },
      { path: 'my-tasks', name: 'MyTasks', component: () => import('../views/MyTasks.vue'), meta: { title: '我的待办' } },
      { path: 'ai-assistant', name: 'AiAssistant', component: () => import('../views/AiAssistant.vue'), meta: { title: 'AI 助手' } },
      { path: 'achievements', name: 'Achievements', component: () => import('../views/Achievements.vue'), meta: { title: '成果中心' } },
      { path: 'feedbacks', name: 'FeedbackCenter', component: () => import('../views/FeedbackCenter.vue'), meta: { title: '指导教师工作台', roles: ['TEACHER', 'ADMIN'] } },
      { path: 'notifications', name: 'Notifications', component: () => import('../views/Notifications.vue'), meta: { title: '通知中心' } },
      { path: 'admin', name: 'AdminConsole', component: () => import('../views/AdminConsole.vue'), meta: { title: '管理后台', roles: ['ADMIN'] } },
      { path: 'profile', name: 'Profile', component: () => import('../views/Profile.vue'), meta: { title: '个人中心' } },
    ],
  },
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach(to => {
  const auth = useAuthStore()
  if (!to.meta.public && !auth.isLoggedIn) {
    return { name: 'Login', query: { redirect: to.fullPath } }
  }
  if ((to.name === 'Login' || to.name === 'Register') && auth.isLoggedIn) {
    return { name: 'Dashboard' }
  }
  // 角色受限页面:无权访问时回落到工作台
  if (to.meta.roles && !to.meta.roles.includes(auth.user?.role)) {
    return { name: 'Dashboard' }
  }
  document.title = (to.meta.title ? to.meta.title + ' - ' : '') + '高校双向组队平台'
})

export default router
