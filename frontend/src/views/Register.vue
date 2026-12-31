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

      <h1 class="hero-title">把你的擅长,<br />写进档案。</h1>
      <p class="hero-sub">完善技能标签与能力档案,岗位推荐会越来越准;负责人也能在邀请前先认识你。</p>

      <div class="hero-tags">
        <span>技能标签匹配</span><span>能力档案</span><span>每周投入时间</span>
      </div>

      <div class="hero-graph" aria-hidden="true">
        <i class="link k1"></i><i class="link k2"></i><i class="link k3"></i>
        <i class="node n1"></i>
        <i class="node n2 amber"></i>
        <i class="node n3 ghost"></i>
      </div>

      <div class="hero-foot">面向高校项目组建与过程管理</div>
    </section>

    <section class="panel">
      <div class="panel-box">
        <h2>注册账号</h2>
        <p class="panel-tip">加入平台,找到你的理想团队</p>
        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" size="large" class="auth-form">
          <el-form-item label="用户名" prop="username">
            <el-input v-model="form.username" placeholder="用于登录" autocomplete="username" :prefix-icon="User" />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input v-model="form.password" type="password" placeholder="至少 6 位"
              autocomplete="new-password" show-password :prefix-icon="Lock" />
          </el-form-item>
          <el-form-item label="真实姓名" prop="realName">
            <el-input v-model="form.realName" placeholder="请输入真实姓名" autocomplete="name" />
          </el-form-item>
          <el-row :gutter="10">
            <el-col :span="12">
              <el-form-item label="学号（选填）" prop="studentNo">
                <el-input v-model="form.studentNo" placeholder="请输入学号" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="年级" prop="grade">
                <el-input-number v-model="form.grade" :min="1" :max="6" style="width:100%" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="学院（选填）" prop="college">
            <el-input v-model="form.college" placeholder="请输入学院" />
          </el-form-item>
          <el-form-item label="邮箱（选填）" prop="email">
            <el-input v-model="form.email" placeholder="请输入邮箱" autocomplete="email" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" class="submit" :loading="loading" @click="onSubmit">注 册</el-button>
          </el-form-item>
        </el-form>
        <div class="alt">已有账号?<router-link to="/login">去登录</router-link></div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { register } from '../api'

const router = useRouter()
const formRef = ref()
const loading = ref(false)
const form = reactive({
  username: '', password: '', realName: '', studentNo: '', college: '', grade: 1, email: '',
})
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, message: '密码至少6位', trigger: 'blur' },
  ],
  realName: [{ required: true, message: '请输入真实姓名', trigger: 'blur' }],
}

const onSubmit = () => {
  formRef.value.validate(async valid => {
    if (!valid) return
    loading.value = true
    try {
      await register({ ...form, grade: form.grade || undefined })
      ElMessage.success('注册成功,请登录')
      router.push('/login')
    } catch { /* 拦截器已提示 */ } finally {
      loading.value = false
    }
  })
}
</script>

<style scoped>
.login-page { height: 100vh; display: flex; overflow: hidden; }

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

.hero-title { margin-top: auto; font-size: 46px; line-height: 1.24; font-weight: 700; letter-spacing: 1px; }
.hero-sub { margin: 18px 0 0; max-width: 30em; font-size: 15px; line-height: 1.8; color: rgba(255, 255, 255, 0.68); }
.hero-tags { display: flex; gap: 10px; margin-top: 22px; }
.hero-tags span {
  padding: 4px 14px; border-radius: 999px; font-size: 13px;
  border: 1px solid rgba(255, 255, 255, 0.22); color: rgba(255, 255, 255, 0.82);
}

.hero-graph { position: absolute; right: 0; bottom: 0; width: 420px; height: 300px; pointer-events: none; animation: graphFloat 7s ease-in-out 1.2s infinite alternate; }
.node, .link { position: absolute; display: block; }
.node {
  width: 14px; height: 14px; border-radius: 50%; background: rgba(255, 255, 255, 0.92);
  opacity: 0; animation: node-pop 0.5s ease forwards;
}
.node.amber { background: var(--accent); }
.node.ghost { background: transparent; border: 1.5px solid rgba(255, 255, 255, 0.55); }
.link {
  height: 1.5px; background: rgba(255, 255, 255, 0.22); transform-origin: 0 0;
  transform: rotate(var(--angle)) scaleX(0); animation: link-draw 0.6s ease forwards;
}
.n1 { left: 40px; top: 210px; animation-delay: 0.15s; }
.n2 { left: 190px; top: 130px; animation-delay: 0.35s; }
.n3 { left: 330px; top: 210px; animation-delay: 0.55s; }
.k1 { --angle: -28deg; left: 47px; top: 217px; width: 165px; animation-delay: 0.6s; }
.k2 { --angle: 29.6deg; left: 197px; top: 137px; width: 158px; animation-delay: 0.75s; }
.k3 { --angle: -28.8deg; left: 197px; top: 137px; width: 146px; animation-delay: 0.9s; }
@keyframes node-pop { from { opacity: 0; transform: scale(0.5); } to { opacity: 1; transform: scale(1); } }
@keyframes link-draw { to { transform: rotate(var(--angle)) scaleX(1); } }
@keyframes graphFloat { to { transform: translate(-8px, -5px); } }

.hero-foot { margin-top: auto; padding-top: 24px; color: rgba(255, 255, 255, 0.68); font-size: 12px; letter-spacing: 1px; }

.panel {
  flex: 1; display: flex; align-items: flex-start; justify-content: center;
  padding: 24px 0; overflow-y: auto;
  background:
    radial-gradient(circle at 100% 12%, rgba(181, 154, 97, 0.1), transparent 16rem),
    radial-gradient(circle at 5% 100%, rgba(120, 133, 141, 0.055), transparent 17rem),
    var(--card);
}
.panel-box { width: 392px; padding: 16px 8px; animation: formArrive 0.42s var(--ease-out) both; }
@keyframes formArrive { from { transform: translateY(10px); } }
.panel-box h2 { font-size: 26px; font-weight: 700; color: var(--ink); }
.panel-tip { color: var(--ink-2); font-size: 14px; margin: 6px 0 20px; }
.auth-form :deep(.el-form-item__label) {
  margin-bottom: 3px; color: var(--ink-2); font-size: 12px; line-height: 17px;
}
.auth-form :deep(.el-form-item) { margin-bottom: 12px; }
.submit { width: 100%; letter-spacing: 6px; }
.alt { text-align: center; font-size: 13px; color: var(--ink-2); }
.alt a { color: var(--brand-600); text-decoration: none; font-weight: 600; }

@media (max-width: 880px) {
  .hero { display: none; }
  .panel-box { width: min(420px, 94vw); }
}
</style>
