<template>
  <el-card class="page-card">
    <template #header>
      <div class="card-head">
        <span>成员列表({{ members.length }})</span>
        <div class="head-ops">
          <el-button v-if="canLeave" size="small" plain type="warning" @click="$emit('leave')">退出团队</el-button>
          <el-button v-if="isLeader" size="small" type="primary" @click="$emit('publish')">发布招募</el-button>
        </div>
      </div>
    </template>
    <el-table :data="members" size="default">
      <el-table-column prop="realName" label="姓名" width="100" />
      <el-table-column prop="username" label="用户名" width="120" />
      <el-table-column prop="college" label="学院" min-width="120" />
      <el-table-column label="角色" width="96">
        <template #default="{ row }">
          <el-tag :type="roleType(row.role)" size="small">{{ roleLabel(row.role) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="加入时间" width="160">
        <template #default="{ row }">{{ (row.joinTime || '').replace('T', ' ') }}</template>
      </el-table-column>
      <el-table-column v-if="isLeader" label="操作" width="248" fixed="right">
        <template #default="{ row }">
          <template v-if="row.role !== 'LEADER'">
            <el-button link type="primary" @click="$emit('set-role', row, row.role === 'VICE_LEADER' ? 'MEMBER' : 'VICE_LEADER')">
              {{ row.role === 'VICE_LEADER' ? '取消副队长' : '设为副队长' }}
            </el-button>
            <el-button link type="warning" @click="$emit('transfer', row)">转让队长</el-button>
            <el-button link type="danger" @click="$emit('remove', row)">移除</el-button>
          </template>
          <span v-else class="dim">—</span>
        </template>
      </el-table-column>
    </el-table>
  </el-card>
</template>

<script setup>
defineProps({
  members: { type: Array, default: () => [] },
  isLeader: { type: Boolean, default: false },
  canLeave: { type: Boolean, default: false },
})
defineEmits(['remove', 'publish', 'set-role', 'transfer', 'leave'])

const roleLabel = role => ({ LEADER: '负责人', VICE_LEADER: '副队长', MEMBER: '成员' }[role] || '成员')
const roleType = role => ({ LEADER: 'danger', VICE_LEADER: 'warning', MEMBER: 'info' }[role] || 'info')
</script>

<style scoped>
.card-head { display: flex; justify-content: space-between; align-items: center; gap: 10px; }
.head-ops { display: flex; align-items: center; gap: 8px; }
.head-ops :deep(.el-button + .el-button) { margin-left: 0; }
</style>
