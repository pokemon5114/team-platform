<template>
  <div class="login-page">
    <section class="hero">
      <div class="hero-logo">
        <span class="hero-mark">
          <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="#fff" stroke-width="2" stroke-linecap="round">
            <circle cx="6" cy="7" r="2.4" /><circle cx="18" cy="7" r="2.4" /><circle cx="12" cy="17" r="2.4" />
            <path d="M7.8 8.8 10.8 15M16.2 8.8 13.2 15M8.5 7h7" />
          </svg>
        </span>
        <b>双向组队平台</b>
      </div>

      <h1 class="hero-title">好的队伍,<br />彼此看见。</h1>
      <p class="hero-sub">负责人发布招募,学生主动申请;技能标签双向匹配,让合适的人相遇在同一个团队。</p>

      <div class="hero-tags">
        <span>学科竞赛组队</span><span>自定义项目组队</span><span>轻量过程管理</span>
      </div>

      <div class="hero-graph" aria-hidden="true">
        <i class="link k1"></i><i class="link k2"></i><i class="link k3"></i><i class="link k4"></i><i class="link k5"></i>
        <i class="node n1"></i>
        <i class="node n2 big"></i>
        <i class="node n3 amber"></i>
        <i class="node n4 ghost"></i>
        <i class="node n5 ghost"></i>
      </div>

      <div class="hero-foot">面向高校项目组建与过程管理</div>
    </section>

    <section class="panel">
      <div class="panel-box">
        <h2>登录</h2>
        <p class="panel-tip">使用平台账号继续</p>
        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" size="large" class="auth-form">
          <el-form-item label="用户名" prop="username">
            <el-input id="login-username" v-model="form.username" placeholder="请输入用户名"
              autocomplete="username" :prefix-icon="User" />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input id="login-password" v-model="form.password" type="password" placeholder="请输入密码"
              autocomplete="current-password" show-password :prefix-icon="Lock"
              @keyup.enter="onSubmit" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" class="submit" :loading="loading" @click="onSubmit">登 录</el-button>
          </el-form-item>
        </el-form>
        <div class="alt">还没有账号?<router-link to="/register">立即注册</router-link></div>
        <el-divider>演示账号,点击填入</el-divider>
        <div class="demo">
          <button v-for="acc in demoAccounts" :key="acc.u" type="button" class="demo-chip" @click="quickFill(acc.u, acc.p)">
            {{ acc.u }}
          </button>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { useAuthStore } from '../store/auth'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const formRef = ref()
const loading = ref(false)
const form = reactive({ username: '', password: '' })
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}
const demoAccounts = [
  { u: 'student001', p: 'student123' },
  { u: 'student002', p: 'student123' },
  { u: 'student003', p: 'student123' },
  { u: 'student004', p: 'student123' },
  { u: 'student005', p: 'student123' },
  { u: 'teacher01', p: 'teacher123' },
  { u: 'admin', p: 'admin123' },
]

const quickFill = (u, p) => {
  form.username = u
  form.password = p
}

const onSubmit = () => {
  formRef.value.validate(async valid => {
    if (!valid) return
    loading.value = true
    try {
      await auth.login(form.username, form.password)
      ElMessage.success('登录成功')
      router.push(route.query.redirect || '/dashboard')
    } catch { /* 拦截器已提示 */ } finally {
      loading.value = false
    }
  })
}
</script>

<style scoped>
.login-page { height: 100vh; display: flex; overflow: hidden; }

/* ---- 左侧品牌区:全站唯一放胆的地方 ---- */
.hero {
  flex: 1.15; position: relative; overflow: hidden; color: #fff;
  background:
    radial-gradient(circle at 16% 18%, rgba(135, 159, 141, 0.22), transparent 17rem),
    radial-gradient(circle at 92% 82%, rgba(181, 154, 97, 0.17), transparent 20rem),
    linear-gradient(145deg, var(--brand-900), #1c2d25);
  padding: 44px 52px; display: flex; flex-direction: column;
}
.hero-logo { display: flex; align-items: center; gap: 10px; }
.hero-mark {
  width: 36px; height: 36px; border-radius: 10px;
  background: linear-gradient(135deg, var(--brand-400), var(--brand-600) 62%, var(--accent));
  display: flex; align-items: center; justify-content: center;
  box-shadow: 0 7px 18px rgba(0, 0, 0, 0.24), inset 0 1px 0 rgba(255, 255, 255, 0.25);
}
.hero-logo b { font-size: 16px; letter-spacing: 0.5px; }

.hero-title {
  margin-top: auto; font-size: 52px; line-height: 1.22; font-weight: 700; letter-spacing: 1px;
}
.hero-sub {
  margin: 18px 0 0; max-width: 30em; font-size: 15px; line-height: 1.8; color: rgba(255, 255, 255, 0.68);
}
.hero-tags { display: flex; gap: 10px; margin-top: 22px; }
.hero-tags span {
  padding: 4px 14px; border-radius: 999px; font-size: 13px;
  border: 1px solid rgba(255, 255, 255, 0.22); color: rgba(255, 255, 255, 0.82);
}

.hero-graph { position: absolute; right: 0; bottom: 0; width: 520px; height: 360px; pointer-events: none; animation: graphFloat 7s ease-in-out 1.2s infinite alternate; }
.node, .link { position: absolute; display: block; }
.node {
  width: 14px; height: 14px; border-radius: 50%; background: rgba(255, 255, 255, 0.92);
  opacity: 0; animation: node-pop 0.5s ease forwards;
}
.node.big { width: 20px; height: 20px; }
.node.amber { background: var(--accent); }
.node.ghost { background: transparent; border: 1.5px solid rgba(255, 255, 255, 0.55); }
.link {
  height: 1.5px; background: rgba(255, 255, 255, 0.22); transform-origin: 0 0;
  transform: rotate(var(--angle)) scaleX(0); animation: link-draw 0.6s ease forwards;
}

.n1 { left: 40px; top: 250px; animation-delay: 0.15s; }
.n2 { left: 170px; top: 190px; animation-delay: 0.3s; }
.n3 { left: 300px; top: 260px; animation-delay: 0.45s; }
.n4 { left: 250px; top: 90px; animation-delay: 0.6s; }
.n5 { left: 420px; top: 150px; animation-delay: 0.75s; }
.k1 { --angle: -24.8deg; left: 47px; top: 257px; width: 143px; animation-delay: 0.55s; }
.k2 { --angle: 28.3deg; left: 180px; top: 200px; width: 148px; animation-delay: 0.7s; }
.k3 { --angle: -51.3deg; left: 180px; top: 200px; width: 128px; animation-delay: 0.8s; }
.k4 { --angle: -42.5deg; left: 306px; top: 266px; width: 163px; animation-delay: 0.95s; }
.k5 { --angle: 19.4deg; left: 255px; top: 95px; width: 180px; animation-delay: 1.05s; }
@keyframes node-pop { from { opacity: 0; transform: scale(0.5); } to { opacity: 1; transform: scale(1); } }
@keyframes link-draw { to { transform: rotate(var(--angle)) scaleX(1); } }
@keyframes graphFloat { to { transform: translate(-8px, -5px); } }

.hero-foot { margin-top: auto; padding-top: 24px; color: rgba(255, 255, 255, 0.68); font-size: 12px; letter-spacing: 1px; }

/* ---- 右侧表单区 ---- */
.panel {
  flex: 1; display: flex; align-items: center; justify-content: center;
  background:
    radial-gradient(circle at 100% 12%, rgba(181, 154, 97, 0.1), transparent 16rem),
    radial-gradient(circle at 5% 100%, rgba(120, 133, 141, 0.055), transparent 17rem),
    var(--card);
}
.panel-box { width: 372px; padding: 24px 8px; animation: formArrive 0.42s var(--ease-out) both; }
@keyframes formArrive { from { transform: translateY(10px); } }
.panel-box h2 { font-size: 26px; font-weight: 700; color: var(--ink); }
.panel-tip { color: var(--ink-2); font-size: 14px; margin: 6px 0 24px; }
.auth-form :deep(.el-form-item__label) {
  margin-bottom: 4px; color: var(--ink-2); font-size: 12.5px; line-height: 18px;
}
.auth-form :deep(.el-form-item) { margin-bottom: 16px; }
.submit { width: 100%; letter-spacing: 6px; }
.alt { text-align: center; font-size: 13px; color: var(--ink-2); }
.alt a { color: var(--brand-600); text-decoration: none; font-weight: 600; }
.demo { display: flex; justify-content: center; gap: 8px; flex-wrap: wrap; }
.demo-chip {
  border: 1px solid var(--line); background: #fff; color: #4f605b;
  font-size: 12px; padding: 4px 12px; border-radius: 999px; cursor: pointer;
  transition: transform var(--motion-fast) var(--ease-out), box-shadow var(--motion-fast) ease,
    border-color var(--motion-fast) ease, color var(--motion-fast) ease, background var(--motion-fast) ease;
}
.demo-chip:hover { transform: translateY(-2px); border-color: var(--brand-500); color: var(--brand-700); background: var(--brand-50); box-shadow: 0 5px 12px rgba(80, 111, 91, 0.12); }
.demo-chip:active { transform: translateY(0) scale(0.96); }

@media (max-width: 880px) {
  .hero { display: none; }
  .panel-box { width: min(400px, 92vw); }
}
</style>
