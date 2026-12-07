<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="任务名称" clearable style="width: 200px" @keyup.enter="load" />
      <el-select v-model="query.status" clearable placeholder="执行结果" style="width: 130px" @change="load">
        <el-option label="成功" value="SUCCESS" />
        <el-option label="失败" value="FAIL" />
        <el-option label="执行中" value="RUNNING" />
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
      <div class="spacer"></div>
      <el-button icon="Refresh" @click="load">刷新</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="jobName" label="任务名称" min-width="170" />
      <el-table-column prop="triggerType" label="触发方式" width="100" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="row.triggerType === 'MANUAL' ? 'warning' : 'primary'">
            {{ row.triggerType === 'MANUAL' ? '手动' : '定时' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="结果" width="100" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="statusType(row.status)">{{ statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="耗时" width="100">
        <template #default="{ row }">{{ row.duration != null ? row.duration + 'ms' : '-' }}</template>
      </el-table-column>
      <el-table-column prop="startTime" label="开始时间" width="170" />
      <el-table-column prop="endTime" label="结束时间" width="170" />
      <el-table-column label="操作" width="90" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="showLog(row)">日志</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :total="total"
        layout="total, sizes, prev, pager, next"
        @current-change="load"
        @size-change="load"
      />
    </div>

    <el-dialog v-model="logVisible" title="执行日志" width="720px">
      <el-descriptions v-if="current" :column="2" border size="small" class="mb10">
        <el-descriptions-item label="任务">{{ current.jobName }}</el-descriptions-item>
        <el-descriptions-item label="结果">
          <el-tag size="small" :type="statusType(current.status)">{{ statusLabel(current.status) }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="开始">{{ current.startTime }}</el-descriptions-item>
        <el-descriptions-item label="结束">{{ current.endTime || '-' }}</el-descriptions-item>
      </el-descriptions>
      <div class="pre-block log-block">{{ current?.message || '（无输出）' }}</div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import service from '@/api/request'

const route = useRoute()
const loading = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive({
  jobId: route.query.jobId ? Number(route.query.jobId) : null as any,
  keyword: (route.query.keyword as string) || '',
  status: '',
  page: 1,
  size: 10
})
const logVisible = ref(false)
const current = ref<any>(null)

function statusLabel(status: string) {
  return { SUCCESS: '成功', FAIL: '失败', RUNNING: '执行中' }[status] || status
}

function statusType(status: string) {
  return { SUCCESS: 'success', FAIL: 'danger', RUNNING: 'warning' }[status] || 'info'
}

async function load() {
  loading.value = true
  try {
    const res: any = await service.get('/job/logs', { params: query })
    rows.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

function showLog(row: any) {
  current.value = row
  logVisible.value = true
}

onMounted(load)
</script>

<style scoped>
.mb10 {
  margin-bottom: 10px;
}

.log-block {
  max-height: 420px;
}
</style>