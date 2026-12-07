<template>
  <el-drawer
    :model-value="modelValue"
    size="740px"
    title="流程详情"
    @update:model-value="(v: boolean) => emit('update:modelValue', v)"
    @open="load"
  >
    <div v-loading="loading">
      <template v-if="data.instance">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="标题" :span="2">{{ data.instance.title }}</el-descriptions-item>
          <el-descriptions-item label="流程">{{ data.instance.definitionName }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag size="small" :type="statusType(data.instance.status)">{{ statusLabel(data.instance.status) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="发起人">{{ data.instance.initiatorName }}</el-descriptions-item>
          <el-descriptions-item label="当前节点">{{ data.instance.currentNode || '-' }}</el-descriptions-item>
          <el-descriptions-item label="发起时间">{{ data.instance.createTime }}</el-descriptions-item>
          <el-descriptions-item label="结束时间">{{ data.instance.endTime || '-' }}</el-descriptions-item>
        </el-descriptions>

        <h4 class="section-title">申请内容</h4>
        <el-descriptions v-if="formRows.length" :column="2" border size="small">
          <el-descriptions-item v-for="item in formRows" :key="item.key" :label="item.label">
            {{ item.value }}
          </el-descriptions-item>
        </el-descriptions>
        <el-empty v-else description="无表单数据" :image-size="60" />

        <h4 class="section-title">审批进度</h4>
        <el-timeline class="timeline">
          <el-timeline-item
            v-for="record in data.records || []"
            :key="record.id"
            :timestamp="record.createTime"
            :color="recordColor(record.action)"
            placement="top"
          >
            <div class="record-line">
              <el-tag size="small" :type="recordTagType(record.action)">{{ actionLabel(record.action) }}</el-tag>
              <b v-if="record.nodeName">{{ record.nodeName }}</b>
              <span class="operator">{{ record.operatorName || '系统' }}</span>
            </div>
            <div v-if="record.comment" class="record-comment">{{ record.comment }}</div>
          </el-timeline-item>
        </el-timeline>

        <h4 class="section-title">任务明细</h4>
        <el-table :data="data.tasks || []" border size="small">
          <el-table-column prop="nodeName" label="节点" width="140" />
          <el-table-column prop="assigneeName" label="处理人" width="120" />
          <el-table-column label="状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="taskStatusType(row.status)">{{ taskStatusLabel(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="创建时间" width="165" />
          <el-table-column prop="completeTime" label="完成时间" width="165" />
        </el-table>

        <h4 class="section-title">抄送（{{ (data.ccs || []).length }}）</h4>
        <div v-if="data.ccs?.length" class="cc-tags">
          <el-tag v-for="cc in data.ccs" :key="cc.id" :type="cc.readFlag === 1 ? 'info' : 'warning'" size="small">
            {{ cc.userName }} {{ cc.readFlag === 1 ? '· 已读' : '· 未读' }}
          </el-tag>
        </div>
        <span v-else class="muted">无抄送</span>
      </template>
    </div>
  </el-drawer>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import service from '@/api/request'

const props = defineProps<{ modelValue: boolean; instanceId: number | null }>()
const emit = defineEmits(['update:modelValue'])
const loading = ref(false)
const data = ref<any>({})

const formRows = computed(() => {
  const instance = data.value.instance
  if (!instance?.formData) return []
  let values: any = {}
  try {
    values = JSON.parse(instance.formData)
  } catch {
    return []
  }
  const fields = data.value.formFields || []
  return Object.entries(values).map(([key, value]) => {
    const field = fields.find((f: any) => f.key === key)
    return {
      key,
      label: field?.label || key,
      value: formatValue(value)
    }
  })
})

function formatValue(value: any) {
  if (value === null || value === undefined || value === '') return '-'
  if (typeof value === 'object') return JSON.stringify(value)
  return String(value)
}

async function load() {
  if (!props.instanceId) return
  loading.value = true
  try {
    const res: any = await service.get(`/wf/instances/${props.instanceId}`)
    data.value = res.data || {}
  } finally {
    loading.value = false
  }
}

function statusLabel(status: string) {
  return { RUNNING: '审批中', APPROVED: '已通过', REJECTED: '已驳回', CANCELLED: '已撤回' }[status] || status
}

function statusType(status: string) {
  return { RUNNING: 'primary', APPROVED: 'success', REJECTED: 'danger', CANCELLED: 'info' }[status] || 'info'
}

function actionLabel(action: string) {
  return {
    START: '发起', ARRIVE: '到达', APPROVE: '同意', REJECT: '驳回',
    TRANSFER: '转办', ADD_SIGN: '加签', CC: '抄送', SKIP: '跳过',
    CANCEL: '撤回', END: '完成'
  }[action] || action
}

function recordTagType(action: string) {
  return {
    APPROVE: 'success', END: 'success', REJECT: 'danger', CANCEL: 'info',
    TRANSFER: 'warning', ADD_SIGN: 'warning', SKIP: 'info', CC: 'info'
  }[action] || 'primary'
}

function recordColor(action: string) {
  return {
    APPROVE: '#67c23a', END: '#67c23a', REJECT: '#f56c6c', CANCEL: '#909399',
    TRANSFER: '#e6a23c', ADD_SIGN: '#e6a23c', SKIP: '#c0c4cc', CC: '#909399'
  }[action] || '#409eff'
}

function taskStatusLabel(status: string) {
  return { PENDING: '待处理', DONE: '已完成', CANCELLED: '已取消' }[status] || status
}

function taskStatusType(status: string) {
  return { PENDING: 'warning', DONE: 'success', CANCELLED: 'info' }[status] || 'info'
}
</script>

<style scoped>
.section-title {
  margin: 20px 0 10px;
  padding-left: 8px;
  border-left: 3px solid #409eff;
  font-size: 14px;
}

.timeline {
  padding-left: 4px;
}

.record-line {
  display: flex;
  gap: 8px;
  align-items: center;
}

.operator {
  color: #909399;
  font-size: 12.5px;
}

.record-comment {
  margin-top: 6px;
  color: #5b6b85;
  font-size: 13px;
  background: #f7f9fc;
  border: 1px solid #eef1f7;
  border-radius: 8px;
  padding: 7px 10px;
}

.cc-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.muted {
  color: #909399;
  font-size: 13px;
}
</style>