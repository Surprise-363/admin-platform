<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="流程标题" clearable style="width: 220px" @keyup.enter="load" />
      <el-select v-model="query.status" clearable placeholder="状态" style="width: 130px" @change="load">
        <el-option label="审批中" value="RUNNING" />
        <el-option label="已通过" value="APPROVED" />
        <el-option label="已驳回" value="REJECTED" />
        <el-option label="已撤回" value="CANCELLED" />
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="title" label="标题" min-width="200" />
      <el-table-column prop="definitionName" label="流程" width="140" />
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="statusType(row.status)">{{ statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="currentNode" label="当前节点" width="150" />
      <el-table-column prop="initiatorName" label="发起人" width="110" />
      <el-table-column prop="createTime" label="发起时间" width="170" />
      <el-table-column prop="endTime" label="结束时间" width="170" />
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="showDetail(row)">详情</el-button>
          <el-button v-if="row.status === 'RUNNING'" link type="warning" @click="cancel(row)">终止</el-button>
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

    <InstanceDetail v-model="detailVisible" :instance-id="currentInstanceId" />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import service from '@/api/request'
import InstanceDetail from '../components/InstanceDetail.vue'

const loading = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive({ keyword: '', status: '', page: 1, size: 10 })
const detailVisible = ref(false)
const currentInstanceId = ref<number | null>(null)

function statusLabel(status: string) {
  return { RUNNING: '审批中', APPROVED: '已通过', REJECTED: '已驳回', CANCELLED: '已撤回' }[status] || status
}

function statusType(status: string) {
  return { RUNNING: 'primary', APPROVED: 'success', REJECTED: 'danger', CANCELLED: 'info' }[status] || 'info'
}

async function load() {
  loading.value = true
  try {
    const res: any = await service.get('/wf/instances/monitor', { params: query })
    rows.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

function showDetail(row: any) {
  currentInstanceId.value = row.id
  detailVisible.value = true
}

async function cancel(row: any) {
  await ElMessageBox.confirm(`确认终止流程「${row.title}」吗？`, '提示', { type: 'warning' })
  await service.post(`/wf/instances/${row.id}/cancel`)
  ElMessage.success('已终止')
  load()
}

onMounted(load)
</script>