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
      <div class="spacer"></div>
      <el-button type="primary" icon="Promotion" @click="openStart">发起流程</el-button>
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
          <el-button v-if="row.status === 'RUNNING'" link type="warning" @click="cancel(row)">撤回</el-button>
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

    <el-dialog v-model="startVisible" title="发起流程" width="600px" destroy-on-close>
      <el-form label-width="100px">
        <el-form-item label="选择流程" required>
          <el-select v-model="startDefinitionId" placeholder="请选择已发布的流程" style="width: 100%" @change="onDefinitionChange">
            <el-option
              v-for="definition in definitions"
              :key="definition.id"
              :label="`${definition.name}（${definition.category || '未分类'}）`"
              :value="definition.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="流程标题">
          <el-input v-model="startTitle" placeholder="不填则使用流程名称" />
        </el-form-item>
        <el-divider v-if="startFields.length" content-position="left">申请内容</el-divider>
        <el-form-item
          v-for="field in startFields"
          :key="field.key"
          :label="field.label"
          :required="field.required"
        >
          <el-input
            v-if="field.type === 'textarea'"
            v-model="startValues[field.key]"
            type="textarea"
            :rows="3"
          />
          <el-input v-else-if="field.type === 'text'" v-model="startValues[field.key]" />
          <el-input-number
            v-else-if="field.type === 'number'"
            v-model="startValues[field.key]"
            :controls-position="'right'"
            style="width: 100%"
          />
          <el-date-picker
            v-else-if="field.type === 'date'"
            v-model="startValues[field.key]"
            type="date"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
          <el-select v-else-if="field.type === 'select'" v-model="startValues[field.key]" style="width: 100%">
            <el-option v-for="option in field.options || []" :key="option" :label="option" :value="option" />
          </el-select>
          <el-input v-else v-model="startValues[field.key]" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="startVisible = false">取消</el-button>
        <el-button type="primary" :loading="starting" @click="doStart">提交</el-button>
      </template>
    </el-dialog>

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

const startVisible = ref(false)
const starting = ref(false)
const definitions = ref<any[]>([])
const startDefinitionId = ref<number | null>(null)
const startTitle = ref('')
const startFields = ref<any[]>([])
const startValues = reactive<Record<string, any>>({})

function statusLabel(status: string) {
  return { RUNNING: '审批中', APPROVED: '已通过', REJECTED: '已驳回', CANCELLED: '已撤回' }[status] || status
}

function statusType(status: string) {
  return { RUNNING: 'primary', APPROVED: 'success', REJECTED: 'danger', CANCELLED: 'info' }[status] || 'info'
}

async function load() {
  loading.value = true
  try {
    const res: any = await service.get('/wf/instances/initiated', { params: query })
    rows.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

async function openStart() {
  const res: any = await service.get('/wf/definitions/startable')
  definitions.value = res.data || []
  if (!definitions.value.length) {
    ElMessage.warning('暂无可发起的流程，请先在流程定义中发布')
    return
  }
  startDefinitionId.value = null
  startTitle.value = ''
  startFields.value = []
  Object.keys(startValues).forEach((key) => delete startValues[key])
  startVisible.value = true
}

async function onDefinitionChange(id: number) {
  const res: any = await service.get(`/wf/definitions/${id}/start-info`)
  let fields: any[] = []
  try {
    fields = JSON.parse(res.data.formConfig || '[]')
  } catch {
    fields = []
  }
  startFields.value = fields
  Object.keys(startValues).forEach((key) => delete startValues[key])
  for (const field of fields) {
    startValues[field.key] = field.type === 'number' ? undefined : ''
  }
}

async function doStart() {
  if (!startDefinitionId.value) {
    ElMessage.warning('请选择流程')
    return
  }
  for (const field of startFields.value) {
    const value = startValues[field.key]
    if (field.required && (value === undefined || value === null || value === '')) {
      ElMessage.warning(`请填写：${field.label}`)
      return
    }
  }
  starting.value = true
  try {
    await service.post('/wf/instances', {
      definitionId: startDefinitionId.value,
      title: startTitle.value,
      formData: JSON.stringify(startValues)
    })
    ElMessage.success('流程发起成功')
    startVisible.value = false
    load()
  } finally {
    starting.value = false
  }
}

function showDetail(row: any) {
  currentInstanceId.value = row.id
  detailVisible.value = true
}

async function cancel(row: any) {
  await ElMessageBox.confirm(`确认撤回流程「${row.title}」吗？`, '提示', { type: 'warning' })
  await service.post(`/wf/instances/${row.id}/cancel`)
  ElMessage.success('已撤回')
  load()
}

onMounted(load)
</script>