<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="流程标题" clearable style="width: 220px" @keyup.enter="load" />
      <el-button type="primary" @click="load">查询</el-button>
      <div class="spacer"></div>
      <el-button icon="Refresh" @click="load">刷新</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="任务ID" width="80" />
      <el-table-column prop="instanceTitle" label="流程标题" min-width="200" />
      <el-table-column prop="nodeName" label="当前节点" width="150" />
      <el-table-column prop="initiatorName" label="发起人" width="110" />
      <el-table-column prop="instanceCreateTime" label="发起时间" width="170" />
      <el-table-column prop="createTime" label="任务到达" width="170" />
      <el-table-column label="操作" width="290" fixed="right">
        <template #default="{ row }">
          <el-button link type="success" @click="openAction(row, 'approve')">同意</el-button>
          <el-button link type="danger" @click="openAction(row, 'reject')">驳回</el-button>
          <el-button link type="warning" @click="openAction(row, 'transfer')">转办</el-button>
          <el-button link type="primary" @click="openAction(row, 'addSign')">加签</el-button>
          <el-button link @click="showDetail(row)">详情</el-button>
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

    <el-dialog v-model="actionVisible" :title="actionTitle" width="480px" destroy-on-close>
      <el-form label-width="80px">
        <el-form-item v-if="actionType === 'transfer'" label="转办给" required>
          <el-select v-model="transferUserId" filterable placeholder="选择用户" style="width: 100%">
            <el-option
              v-for="user in userOptions"
              :key="user.id"
              :label="`${user.nickname}（${user.username}）`"
              :value="user.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item v-if="actionType === 'addSign'" label="加签人" required>
          <el-select v-model="addSignUserIds" multiple filterable placeholder="可多选" style="width: 100%">
            <el-option
              v-for="user in userOptions"
              :key="user.id"
              :label="`${user.nickname}（${user.username}）`"
              :value="user.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="意见">
          <el-input v-model="comment" type="textarea" :rows="3" placeholder="请输入审批意见" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="actionVisible = false">取消</el-button>
        <el-button type="primary" :loading="acting" @click="submitAction">确定</el-button>
      </template>
    </el-dialog>

    <InstanceDetail v-model="detailVisible" :instance-id="currentInstanceId" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import service from '@/api/request'
import InstanceDetail from '../components/InstanceDetail.vue'

const loading = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive({ keyword: '', page: 1, size: 10 })

const detailVisible = ref(false)
const currentInstanceId = ref<number | null>(null)

const actionVisible = ref(false)
const acting = ref(false)
const actionType = ref('')
const currentTask = ref<any>(null)
const comment = ref('')
const transferUserId = ref<number | null>(null)
const addSignUserIds = ref<number[]>([])
const userOptions = ref<any[]>([])

const actionTitle = computed(() => {
  return { approve: '审批同意', reject: '审批驳回', transfer: '转办任务', addSign: '加签' }[actionType.value] || '处理任务'
})

async function load() {
  loading.value = true
  try {
    const res: any = await service.get('/wf/tasks/todo', { params: query })
    rows.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

function openAction(row: any, type: string) {
  currentTask.value = row
  actionType.value = type
  comment.value = ''
  transferUserId.value = null
  addSignUserIds.value = []
  actionVisible.value = true
}

async function submitAction() {
  if (!currentTask.value) return
  acting.value = true
  try {
    const id = currentTask.value.id
    if (actionType.value === 'approve') {
      await service.post(`/wf/tasks/${id}/approve`, { comment: comment.value })
    } else if (actionType.value === 'reject') {
      await service.post(`/wf/tasks/${id}/reject`, { comment: comment.value })
    } else if (actionType.value === 'transfer') {
      if (!transferUserId.value) {
        ElMessage.warning('请选择转办人')
        return
      }
      await service.post(`/wf/tasks/${id}/transfer`, { userId: transferUserId.value, comment: comment.value })
    } else if (actionType.value === 'addSign') {
      if (!addSignUserIds.value.length) {
        ElMessage.warning('请选择加签人')
        return
      }
      await service.post(`/wf/tasks/${id}/add-sign`, { userIds: addSignUserIds.value, comment: comment.value })
    }
    ElMessage.success('操作成功')
    actionVisible.value = false
    load()
  } finally {
    acting.value = false
  }
}

function showDetail(row: any) {
  currentInstanceId.value = row.instanceId
  detailVisible.value = true
}

onMounted(async () => {
  load()
  const res: any = await service.get('/common/user-options')
  userOptions.value = res.data || []
})
</script>