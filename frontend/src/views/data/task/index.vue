<template>
  <div class="page-card">
    <div class="toolbar">
      <el-select v-model="query.type" clearable placeholder="任务类型" style="width: 130px" @change="load">
        <el-option label="导入" value="IMPORT" />
        <el-option label="导出" value="EXPORT" />
      </el-select>
      <el-select v-model="query.status" clearable placeholder="状态" style="width: 140px" @change="load">
        <el-option label="排队中" value="PENDING" />
        <el-option label="处理中" value="RUNNING" />
        <el-option label="成功" value="SUCCESS" />
        <el-option label="部分成功" value="PARTIAL" />
        <el-option label="失败" value="FAIL" />
      </el-select>
      <el-input v-model="query.keyword" placeholder="文件名" clearable style="width: 200px" @keyup.enter="load" />
      <el-button type="primary" @click="load">查询</el-button>
      <div class="spacer"></div>
      <el-button icon="Download" @click="downloadTemplate">下载导入模板</el-button>
      <el-button icon="Upload" type="primary" @click="importVisible = true">导入用户</el-button>
      <el-button icon="Download" type="success" plain @click="exportUsers">导出用户</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column label="类型" width="90" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="row.type === 'IMPORT' ? 'warning' : 'primary'">
            {{ row.type === 'IMPORT' ? '导入' : '导出' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="fileName" label="文件" min-width="220" show-overflow-tooltip />
      <el-table-column label="状态" width="105" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="statusType(row.status)">{{ statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="总行数" width="85" align="center">
        <template #default="{ row }">{{ row.totalRows ?? 0 }}</template>
      </el-table-column>
      <el-table-column label="成功" width="80" align="center">
        <template #default="{ row }">{{ row.successRows ?? 0 }}</template>
      </el-table-column>
      <el-table-column label="失败" width="80" align="center">
        <template #default="{ row }">
          <span :class="{ 'fail-count': row.failRows > 0 }">{{ row.failRows ?? 0 }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="message" label="说明" min-width="200" show-overflow-tooltip />
      <el-table-column prop="createBy" label="创建人" width="100" />
      <el-table-column prop="createTime" label="创建时间" width="170" />
      <el-table-column label="操作" width="170" fixed="right">
        <template #default="{ row }">
          <el-button v-if="row.resultPath" link type="primary" @click="downloadResult(row)">下载结果</el-button>
          <el-button v-perm="'data:task:delete'" link type="danger" @click="remove(row)">删除</el-button>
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

    <el-dialog v-model="importVisible" title="导入用户" width="520px" destroy-on-close>
      <el-upload
        v-model:file-list="fileList"
        drag
        :limit="1"
        :auto-upload="false"
        accept=".xlsx,.xls"
        class="uploader"
      >
        <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
        <div class="el-upload__text">将 Excel 文件拖到此处，或<em>点击选择</em></div>
        <template #tip>
          <div class="el-upload__tip">
            表头：用户名、昵称、部门名称、手机号、邮箱。用户名必填且唯一，部门需与系统中名称一致，默认密码 admin123。
          </div>
        </template>
      </el-upload>
      <template #footer>
        <el-button @click="importVisible = false">取消</el-button>
        <el-button type="primary" :loading="importing" @click="submitImport">开始导入</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import service, { downloadFile } from '@/api/request'

const loading = ref(false)
const importing = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive({ type: '', status: '', keyword: '', page: 1, size: 10 })
const importVisible = ref(false)
const fileList = ref<any[]>([])
let timer: any = null

function statusLabel(status: string) {
  return {
    PENDING: '排队中', RUNNING: '处理中', SUCCESS: '成功', PARTIAL: '部分成功', FAIL: '失败'
  }[status] || status
}

function statusType(status: string) {
  return {
    PENDING: 'info', RUNNING: 'warning', SUCCESS: 'success', PARTIAL: 'warning', FAIL: 'danger'
  }[status] || 'info'
}

async function load() {
  loading.value = true
  try {
    const res: any = await service.get('/data/tasks', { params: query })
    rows.value = res.data.records
    total.value = res.data.total
    scheduleRefresh()
  } finally {
    loading.value = false
  }
}

function scheduleRefresh() {
  if (timer) {
    clearTimeout(timer)
    timer = null
  }
  const running = rows.value.some((r) => r.status === 'PENDING' || r.status === 'RUNNING')
  if (running) {
    timer = setTimeout(load, 3000)
  }
}

async function submitImport() {
  const file = fileList.value[0]?.raw
  if (!file) {
    ElMessage.warning('请选择要导入的文件')
    return
  }
  importing.value = true
  try {
    const fd = new FormData()
    fd.append('file', file)
    await service.post('/data/import/users', fd)
    ElMessage.success('导入任务已提交')
    importVisible.value = false
    fileList.value = []
    query.page = 1
    load()
  } finally {
    importing.value = false
  }
}

async function exportUsers() {
  await service.post('/data/export/users')
  ElMessage.success('导出任务已提交')
  query.page = 1
  load()
}

async function downloadTemplate() {
  await downloadFile('/data/templates/users', '用户导入模板.xlsx')
}

async function downloadResult(row: any) {
  await downloadFile(`/data/tasks/${row.id}/download`, row.fileName)
}

async function remove(row: any) {
  await ElMessageBox.confirm(`确认删除任务「${row.fileName}」吗？`, '提示', { type: 'warning' })
  await service.delete('/data/tasks', { params: { ids: row.id } })
  ElMessage.success('删除成功')
  load()
}

onMounted(load)

onBeforeUnmount(() => {
  if (timer) {
    clearTimeout(timer)
  }
})
</script>

<style scoped>
.fail-count {
  color: #f56c6c;
  font-weight: 600;
}

.uploader {
  width: 100%;
}
</style>