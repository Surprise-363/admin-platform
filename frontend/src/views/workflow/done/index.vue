<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="流程标题" clearable style="width: 220px" @keyup.enter="load" />
      <el-button type="primary" @click="load">查询</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="任务ID" width="80" />
      <el-table-column prop="instanceTitle" label="流程标题" min-width="210" />
      <el-table-column prop="nodeName" label="审批节点" width="150" />
      <el-table-column prop="initiatorName" label="发起人" width="110" />
      <el-table-column prop="instanceCreateTime" label="发起时间" width="170" />
      <el-table-column prop="completeTime" label="完成时间" width="170" />
      <el-table-column label="操作" width="90" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="showDetail(row)">详情</el-button>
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
const query = reactive({ keyword: '', page: 1, size: 10 })
const detailVisible = ref(false)
const currentInstanceId = ref<number | null>(null)

async function load() {
  loading.value = true
  try {
    const res: any = await service.get('/wf/tasks/done', { params: query })
    rows.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

function showDetail(row: any) {
  currentInstanceId.value = row.instanceId
  detailVisible.value = true
}

onMounted(load)
</script>