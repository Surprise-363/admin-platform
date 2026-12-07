<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="流程标题" clearable style="width: 220px" @keyup.enter="load" />
      <el-select v-model="query.readFlag" clearable placeholder="阅读状态" style="width: 130px" @change="load">
        <el-option label="未读" :value="0" />
        <el-option label="已读" :value="1" />
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="instanceTitle" label="流程标题" min-width="220" />
      <el-table-column prop="initiatorName" label="发起人" width="110" />
      <el-table-column prop="instanceCreateTime" label="发起时间" width="170" />
      <el-table-column prop="createTime" label="抄送时间" width="170" />
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="row.readFlag === 1 ? 'info' : 'warning'">
            {{ row.readFlag === 1 ? '已读' : '未读' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="90" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="view(row)">查看</el-button>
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
import service from '@/api/request'
import InstanceDetail from '../components/InstanceDetail.vue'

const loading = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive({ keyword: '', readFlag: null as any, page: 1, size: 10 })
const detailVisible = ref(false)
const currentInstanceId = ref<number | null>(null)

async function load() {
  loading.value = true
  try {
    const res: any = await service.get('/wf/cc', { params: query })
    rows.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

async function view(row: any) {
  currentInstanceId.value = row.instanceId
  detailVisible.value = true
  if (row.readFlag !== 1) {
    await service.post(`/wf/cc/${row.id}/read`)
    row.readFlag = 1
  }
}

onMounted(load)
</script>