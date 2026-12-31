<template>
  <div>
    <PageHeader title="个人中心" subtitle="完善基本信息与能力档案,系统会据此为你推荐更合适的团队" icon="User" />

    <div class="profile-grid">
      <el-card class="page-card" shadow="never">
        <template #header>
          <div class="card-head">
            <span class="card-title"><el-icon><Postcard /></el-icon>基本信息</span>
          </div>
        </template>
        <el-form ref="userFormRef" :model="userForm" :rules="userRules" label-position="top">
          <el-form-item label="用户名">
            <el-input v-model="userForm.username" disabled />
          </el-form-item>
          <el-form-item label="真实姓名" prop="realName">
            <el-input v-model="userForm.realName" placeholder="请输入真实姓名" />
          </el-form-item>
          <el-form-item label="学院">
            <el-input v-model="userForm.college" placeholder="如:计算机学院" />
          </el-form-item>
          <el-form-item label="年级">
            <el-select v-model="userForm.grade" placeholder="请选择年级">
              <el-option v-for="g in grades" :key="g" :label="`${g} 年级`" :value="g" />
            </el-select>
          </el-form-item>
          <el-form-item label="邮箱">
            <el-input v-model="userForm.email" placeholder="用于接收通知" />
          </el-form-item>
          <el-form-item label="手机号">
            <el-input v-model="userForm.phone" placeholder="选填" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="saving" @click="onSaveUser">保存基本信息</el-button>
          </el-form-item>
        </el-form>
      </el-card>

      <div class="right-col">
        <el-card class="page-card" shadow="never">
          <template #header>
            <div class="card-head">
              <span class="card-title"><el-icon><Trophy /></el-icon>能力档案</span>
              <span class="card-tip">用于岗位匹配与负责人识别</span>
            </div>
          </template>
          <el-form label-position="top">
            <el-form-item label="自我介绍">
              <el-input v-model="profileForm.selfIntro" type="textarea" :rows="3" maxlength="1000"
                placeholder="用一两句话介绍你的方向与优势" />
            </el-form-item>
            <el-form-item label="项目经历">
              <el-input v-model="profileForm.projectExp" type="textarea" :rows="3" maxlength="2000"
                placeholder="参与过的项目、担任的角色与成果" />
            </el-form-item>
            <el-form-item label="获奖记录">
              <el-input v-model="profileForm.awardRecord" type="textarea" :rows="2" maxlength="1000"
                placeholder="竞赛、奖学金、荣誉等" />
            </el-form-item>
            <el-form-item label="每周可投入时间">
              <el-slider v-model="profileForm.weeklyHours" :min="0" :max="40" show-input />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="savingProfile" @click="onSaveProfile">保存能力档案</el-button>
            </el-form-item>
          </el-form>
        </el-card>

        <el-card class="page-card" shadow="never">
          <template #header>
            <div class="card-head">
              <span class="card-title"><el-icon><CollectionTag /></el-icon>技能标签</span>
              <span class="card-tip">已选 {{ myTags.length }} 项</span>
            </div>
          </template>
          <div class="tags-box">
            <el-tag v-for="t in myTags" :key="t.id" closable size="large" class="my-tag" @close="onRemoveTag(t)">
              {{ t.tagName }}
              <span class="tag-cat">{{ t.category }}</span>
            </el-tag>
            <span v-if="!myTags.length" class="tag-empty">还没有技能标签,从下方标签库添加</span>
          </div>
          <el-divider />
          <div class="prof-head">
            <span class="card-title"><el-icon><Aim /></el-icon>技能熟练度</span>
            <span class="card-tip">熟练度参与匹配算法加权,越高越贴近岗位要求</span>
          </div>
          <div class="prof-box">
            <div v-for="t in myTags" :key="t.id" class="prof-row">
              <span class="prof-name">{{ t.tagName }}</span>
              <el-select :model-value="t.proficiency || 3" size="small" class="prof-select"
                @change="v => onSetProficiency(t, v)">
                <el-option v-for="lv in proficiencyLevels" :key="lv.value" :label="lv.label" :value="lv.value" />
              </el-select>
              <span class="prof-hint">{{ proficiencyHint(t.proficiency || 3) }}</span>
            </div>
            <span v-if="!myTags.length" class="tag-empty">添加技能标签后即可标注熟练度</span>
          </div>
          <el-divider />
          <div class="add-tag">
            <el-select v-model="selectedTagId" filterable placeholder="从标签库选择" class="tag-select">
              <el-option v-for="s in library" :key="s.id" :label="`${s.tagName}(${s.category})`" :value="s.id"
                :disabled="myTags.some(t => t.id === s.id)" />
            </el-select>
            <el-button type="primary" @click="onAddTag"><el-icon><Plus /></el-icon>添加</el-button>
          </div>
        </el-card>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useAuthStore } from '../store/auth'
import { getMe, updateMe, getMyProfile, updateMyProfile, getMyTags, addMyTag, removeMyTag, getSkillLibrary, updateTagProficiency } from '../api'

const auth = useAuthStore()
const userFormRef = ref()
const saving = ref(false)
const savingProfile = ref(false)
const userForm = reactive({ username: '', realName: '', college: '', grade: 1, email: '', phone: '' })
const userRules = { realName: [{ required: true, message: '请输入真实姓名', trigger: 'blur' }] }
const profileForm = reactive({ selfIntro: '', projectExp: '', awardRecord: '', weeklyHours: 0 })
const myTags = ref([])
const library = ref([])
const selectedTagId = ref(null)
const grades = [1, 2, 3, 4, 5, 6]
// 熟练度 1-5,与后端 proficiencyLabel 保持一致
const proficiencyLevels = [
  { value: 1, label: '了解' },
  { value: 2, label: '熟悉' },
  { value: 3, label: '一般熟练' },
  { value: 4, label: '熟练' },
  { value: 5, label: '精通' },
]
const proficiencyHint = v => ({
  1: '了解概念,需要队友带',
  2: '做过简单任务',
  3: '能独立完成常规任务',
  4: '能独立负责模块',
  5: '可带其他人一起做',
}[v] || '')

const loadAll = async () => {
  const { data: me } = await getMe()
  auth.refreshUser(me)
  Object.assign(userForm, {
    username: me.username, realName: me.realName, college: me.college,
    grade: me.grade || 1, email: me.email, phone: me.phone,
  })
  const { data: profile } = await getMyProfile()
  Object.assign(profileForm, {
    selfIntro: profile.selfIntro || '', projectExp: profile.projectExp || '',
    awardRecord: profile.awardRecord || '', weeklyHours: profile.weeklyHours || 0,
  })
  const { data: tags } = await getMyTags()
  myTags.value = tags
}

const onSaveUser = () => {
  userFormRef.value.validate(async valid => {
    if (!valid) return
    saving.value = true
    try {
      const { data } = await updateMe({ ...userForm })
      auth.refreshUser(data)
      ElMessage.success('保存成功')
    } catch { /* 拦截器已提示 */ } finally {
      saving.value = false
    }
  })
}

const onSaveProfile = async () => {
  savingProfile.value = true
  try {
    await updateMyProfile({ ...profileForm })
    ElMessage.success('档案已保存')
  } catch { /* 拦截器已提示 */ } finally {
    savingProfile.value = false
  }
}

const onAddTag = async () => {
  if (!selectedTagId.value) return ElMessage.warning('请选择标签')
  await addMyTag({ tagId: selectedTagId.value })
  ElMessage.success('已添加')
  selectedTagId.value = null
  const { data } = await getMyTags()
  myTags.value = data
}

const onSetProficiency = async (t, value) => {
  const prev = t.proficiency || 3
  try {
    await updateTagProficiency(t.id, value)
    t.proficiency = value
    ElMessage.success(`「${t.tagName}」熟练度已更新为${proficiencyLevels.find(l => l.value === value)?.label || value}`)
  } catch {
    t.proficiency = prev
    /* 拦截器已提示 */
  }
}

const onRemoveTag = t => {
  ElMessageBox.confirm(`移除技能标签「${t.tagName}」?`, '移除标签', { type: 'warning' })
    .then(async () => {
      await removeMyTag(t.id)
      myTags.value = myTags.value.filter(x => x.id !== t.id)
      ElMessage.success('已移除')
    }).catch(() => {})
}

onMounted(async () => {
  try {
    await loadAll()
  } catch { /* 拦截器已提示 */ }
  try {
    const { data } = await getSkillLibrary()
    library.value = data
  } catch { /* 忽略 */ }
})
</script>

<style scoped>
.profile-grid { display: grid; grid-template-columns: 360px 1fr; gap: 16px; align-items: start; }
.right-col { display: flex; flex-direction: column; gap: 16px; }
.card-head { display: flex; justify-content: space-between; align-items: center; }
.card-title {
  display: inline-flex; align-items: center; gap: 7px;
  font-size: 15px; font-weight: 600; color: var(--ink);
}
.card-title .el-icon { color: var(--brand-500); }
.card-tip { font-size: 12px; color: var(--ink-3); }
.tags-box { min-height: 44px; display: flex; flex-wrap: wrap; gap: 8px; align-items: center; }
.my-tag {
  border-radius: 999px; background: var(--brand-50); border-color: var(--brand-100); color: var(--brand-800);
}
.tag-cat { color: var(--brand-400); font-size: 12px; margin-left: 4px; }
.tag-empty { color: var(--ink-3); font-size: 13px; }
.add-tag { display: flex; gap: 10px; }
.prof-head { display: flex; align-items: baseline; justify-content: space-between; gap: 10px; flex-wrap: wrap; margin-bottom: 10px; }
.prof-box { display: flex; flex-direction: column; gap: 8px; }
.prof-row {
  display: flex; align-items: center; gap: 10px; flex-wrap: wrap;
  padding: 8px 12px; border-radius: var(--radius-sm);
  background: var(--brand-50); border: 1px solid var(--brand-100);
}
.prof-name { font-size: 13px; color: var(--ink); min-width: 72px; font-weight: 600; }
.prof-select { width: 120px; }
.prof-hint { font-size: 11.5px; color: var(--ink-3); }
.tag-select { flex: 1; }
:deep(.el-form-item) { margin-bottom: 18px; }
:deep(.el-form-item__label) { font-weight: 600; color: var(--ink-2); padding-bottom: 6px; }

@media (max-width: 960px) {
  .profile-grid { grid-template-columns: 1fr; }
}
</style>
