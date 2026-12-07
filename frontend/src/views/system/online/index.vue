<template>
  <div class="page-card">
    <div class="toolbar">
      <span class="tip">当前在线 <b>{{ rows.length }}</b> 人（数据保存在单节点内存中）</span>
      <div class="spacer"></div>
      <el-button icon="Refresh" @click="load">刷新</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="userId" label="用户 ID" width="90" />
      <el-table-column prop="username" label="用户名" width="140" />
      <el-table-column prop="nickname" label="昵称" width="140" />
      <el-table-column prop="ip" label="IP 地址" min-width="140" />
      <el-table-column prop="loginTime" label="登录时间" width="170" />
      <el-table-column prop="lastAccess" label="最近活跃" width="170" />
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <el-button v-perm="'system:online:kick'" link type="danger" @click="kick(row)">强制下线</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import service from '@/api/request'

const loading = ref(false)
const rows = ref<any[]>([])

async function load() {
  loading.value = true
  try {
    const res: any = await service.get('/system/online')
    rows.value = res.data || []
  } finally {
    loading.value = false
  }
}

async function kick(row: any) {
  await ElMessageBox.confirm(`确认强制用户「${row.nickname || row.username}」下线吗？`, '提示', { type: 'warning' })
  await service.delete(`/system/online/${row.userId}`)
  ElMessage.success('已强制下线')
  load()
}

onMounted(load)
</script>

<style scoped>
.tip {
  color: #909399;
}
</style>