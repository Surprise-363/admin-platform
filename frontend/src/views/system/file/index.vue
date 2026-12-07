<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="文件名" clearable style="width: 220px" @keyup.enter="load" />
      <el-button type="primary" @click="load">查询</el-button>
      <div class="spacer"></div>
      <el-upload
        v-if="store.hasPerm('system:file:upload')"
        :show-file-list="false"
        :http-request="doUpload"
        :disabled="uploading"
      >
        <el-button type="primary" icon="Upload" :loading="uploading">上传文件</el-button>
      </el-upload>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="originalName" label="文件名" min-width="240" show-overflow-tooltip />
      <el-table-column label="大小" width="110">
        <template #default="{ row }">{{ formatSize(row.size) }}</template>
      </el-table-column>
      <el-table-column prop="contentType" label="类型" min-width="180" show-overflow-tooltip />
      <el-table-column prop="createBy" label="上传人" width="110" />
      <el-table-column prop="createTime" label="上传时间" width="170" />
      <el-table-column label="操作" width="180" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="download(row)">下载</el-button>
          <el-button v-perm="'system:file:delete'" link type="danger" @click="remove(row)">删除</el-button>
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
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import service, { downloadFile } from '@/api/request'
import { useUserStore } from '@/stores/user'

const store = useUserStore()
const loading = ref(false)
const uploading = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive({ keyword: '', page: 1, size: 10 })

function formatSize(size: number) {
  if (!size) return '0 B'
  if (size < 1024) return size + ' B'
  if (size < 1024 * 1024) return (size / 1024).toFixed(1) + ' KB'
  return (size / 1024 / 1024).toFixed(2) + ' MB'
}

async function load() {
  loading.value = true
  try {
    const res: any = await service.get('/system/files', { params: query })
    rows.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

async function doUpload(options: any) {
  uploading.value = true
  try {
    const fd = new FormData()
    fd.append('file', options.file)
    fd.append('category', 'files')
    await service.post('/system/files/upload', fd)
    ElMessage.success('上传成功')
    load()
  } finally {
    uploading.value = false
  }
}

async function download(row: any) {
  await downloadFile(`/system/files/${row.id}/download`, row.originalName)
}

async function remove(row: any) {
  await ElMessageBox.confirm(`确认删除文件「${row.originalName}」吗？`, '提示', { type: 'warning' })
  await service.delete(`/system/files/${row.id}`)
  ElMessage.success('删除成功')
  load()
}

onMounted(load)
</script>