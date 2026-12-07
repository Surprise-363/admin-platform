<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="流程名称 / 编码" clearable style="width: 220px" @keyup.enter="load" />
      <el-select v-model="query.status" clearable placeholder="状态" style="width: 130px" @change="load">
        <el-option label="草稿" :value="0" />
        <el-option label="已发布" :value="1" />
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
      <div class="spacer"></div>
      <el-button v-perm="'wf:definition:add'" type="primary" icon="Plus" @click="openCreate">新增流程</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column prop="name" label="流程名称" width="150" />
      <el-table-column prop="code" label="流程编码" width="120" />
      <el-table-column prop="category" label="分类" width="90" />
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? '已发布' : '草稿' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="remark" label="说明" min-width="180" show-overflow-tooltip />
      <el-table-column prop="updateTime" label="更新时间" width="168" />
      <el-table-column label="操作" width="200" fixed="right">
        <template #default="{ row }">
          <el-button v-perm="'wf:definition:edit'" link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button
            v-if="row.status !== 1"
            v-perm="'wf:definition:publish'"
            link
            type="success"
            @click="publish(row)"
          >发布</el-button>
          <el-button
            v-else
            v-perm="'wf:definition:publish'"
            link
            type="warning"
            @click="unpublish(row)"
          >下线</el-button>
          <el-button v-perm="'wf:definition:delete'" link type="danger" @click="remove(row)">删除</el-button>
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑流程' : '新增流程'" width="880px" top="5vh" destroy-on-close>
      <el-tabs v-model="activeTab">
        <el-tab-pane label="基本信息" name="basic">
          <el-form ref="formRef" :model="form" :rules="rules" label-width="90px" class="basic-form">
            <el-row :gutter="14">
              <el-col :span="12">
                <el-form-item label="流程名称" prop="name">
                  <el-input v-model="form.name" placeholder="如 费用报销审批" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="流程编码" prop="code">
                  <el-input v-model="form.code" placeholder="如 expense" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="分类">
                  <el-input v-model="form.category" placeholder="如 财务、行政" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="说明">
                  <el-input v-model="form.remark" />
                </el-form-item>
              </el-col>
            </el-row>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="表单设计" name="form">
          <div class="hint">定义发起流程时需要填写的字段，节点条件可直接引用字段键，如 days &gt; 3。</div>
          <el-table :data="formFields" border size="small">
            <el-table-column label="字段键" width="150">
              <template #default="{ row }"><el-input v-model="row.key" placeholder="days" /></template>
            </el-table-column>
            <el-table-column label="字段名称" width="150">
              <template #default="{ row }"><el-input v-model="row.label" placeholder="请假天数" /></template>
            </el-table-column>
            <el-table-column label="类型" width="130">
              <template #default="{ row }">
                <el-select v-model="row.type">
                  <el-option label="文本" value="text" />
                  <el-option label="多行文本" value="textarea" />
                  <el-option label="数字" value="number" />
                  <el-option label="日期" value="date" />
                  <el-option label="下拉选择" value="select" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="必填" width="80" align="center">
              <template #default="{ row }"><el-switch v-model="row.required" /></template>
            </el-table-column>
            <el-table-column label="选项（逗号分隔）">
              <template #default="{ row }">
                <el-input v-model="row.optionsText" :disabled="row.type !== 'select'" placeholder="仅下拉选择需要" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="80" align="center">
              <template #default="{ $index }">
                <el-button link type="danger" @click="formFields.splice($index, 1)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-button class="add-btn" icon="Plus" @click="addField">添加字段</el-button>
        </el-tab-pane>

        <el-tab-pane label="流程设计" name="flow">
          <div class="hint">节点按顺序执行；审批节点可配置条件，条件不满足时自动跳过。支持或签（任一人同意）与会签（全部同意）。</div>
          <div class="flow-start-end"><el-tag type="success">开始</el-tag></div>

          <div v-for="(node, index) in nodes" :key="node.uid" class="node-card">
            <div class="node-head">
              <b>节点 {{ index + 1 }}</b>
              <div>
                <el-button link icon="Top" :disabled="index === 0" @click="move(index, -1)">上移</el-button>
                <el-button link icon="Bottom" :disabled="index === nodes.length - 1" @click="move(index, 1)">下移</el-button>
                <el-button link type="danger" icon="Delete" @click="nodes.splice(index, 1)">删除</el-button>
              </div>
            </div>
            <el-row :gutter="12">
              <el-col :span="6">
                <div class="field-label">节点类型</div>
                <el-radio-group v-model="node.type">
                  <el-radio-button value="approval">审批</el-radio-button>
                  <el-radio-button value="cc">抄送</el-radio-button>
                </el-radio-group>
              </el-col>
              <el-col :span="6">
                <div class="field-label">节点名称</div>
                <el-input v-model="node.name" placeholder="如 部门经理审批" />
              </el-col>
              <el-col :span="6">
                <div class="field-label">处理人类型</div>
                <el-radio-group v-model="node.assigneeType" @change="node.assigneeIds = []">
                  <el-radio-button value="role">角色</el-radio-button>
                  <el-radio-button value="user">指定用户</el-radio-button>
                </el-radio-group>
              </el-col>
              <el-col :span="6">
                <div class="field-label">处理人</div>
                <el-select v-model="node.assigneeIds" multiple filterable placeholder="选择角色" style="width: 100%">
                  <template v-if="node.assigneeType === 'role'">
                    <el-option v-for="role in roleOptions" :key="role.id" :label="role.name" :value="role.id" />
                  </template>
                  <template v-else>
                    <el-option
                      v-for="user in userOptions"
                      :key="user.id"
                      :label="`${user.nickname}（${user.username}）`"
                      :value="user.id"
                    />
                  </template>
                </el-select>
              </el-col>
              <el-col v-if="node.type === 'approval'" :span="6" class="mt10">
                <div class="field-label">审批方式</div>
                <el-radio-group v-model="node.mode">
                  <el-radio-button value="OR">或签</el-radio-button>
                  <el-radio-button value="ALL">会签</el-radio-button>
                </el-radio-group>
              </el-col>
              <el-col v-if="node.type === 'approval'" :span="18" class="mt10">
                <div class="field-label">执行条件（留空表示必过）</div>
                <el-input v-model="node.condition" placeholder="如 days > 3 或 amount >= 10000 && dept == '财务部'" />
              </el-col>
            </el-row>
          </div>

          <div class="flow-start-end"><el-tag type="danger">结束</el-tag></div>
          <div class="add-buttons">
            <el-button icon="Plus" @click="addNode('approval')">添加审批节点</el-button>
            <el-button icon="Plus" @click="addNode('cc')">添加抄送节点</el-button>
          </div>
        </el-tab-pane>
      </el-tabs>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import service from '@/api/request'

const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive({ keyword: '', status: null as any, page: 1, size: 10 })

const dialogVisible = ref(false)
const activeTab = ref('basic')
const formRef = ref()
const form = reactive<any>({ id: null, name: '', code: '', category: '', remark: '' })
const rules = {
  name: [{ required: true, message: '请输入流程名称', trigger: 'blur' }],
  code: [{ required: true, message: '请输入流程编码', trigger: 'blur' }]
}

const formFields = ref<any[]>([])
const nodes = ref<any[]>([])
const userOptions = ref<any[]>([])
const roleOptions = ref<any[]>([])
let uid = 0

async function load() {
  loading.value = true
  try {
    const res: any = await service.get('/wf/definitions', { params: query })
    rows.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

function addField() {
  formFields.value.push({ key: '', label: '', type: 'text', required: false, optionsText: '' })
}

function addNode(type: string) {
  uid++
  nodes.value.push({
    uid: `n${Date.now()}_${uid}`,
    id: '',
    type,
    name: type === 'approval' ? '审批节点' : '抄送节点',
    assigneeType: 'role',
    assigneeIds: [],
    mode: 'OR',
    condition: ''
  })
}

function move(index: number, offset: number) {
  const target = index + offset
  const list = nodes.value
  ;[list[index], list[target]] = [list[target], list[index]]
}

function resetForm() {
  Object.assign(form, { id: null, name: '', code: '', category: '', remark: '' })
  formFields.value = []
  nodes.value = []
  activeTab.value = 'basic'
}

function openCreate() {
  resetForm()
  addField()
  addNode('approval')
  dialogVisible.value = true
}

function openEdit(row: any) {
  resetForm()
  Object.assign(form, {
    id: row.id,
    name: row.name,
    code: row.code,
    category: row.category,
    remark: row.remark
  })
  try {
    const fields = JSON.parse(row.formConfig || '[]')
    formFields.value = (fields || []).map((f: any) => ({
      key: f.key,
      label: f.label,
      type: f.type || 'text',
      required: !!f.required,
      optionsText: (f.options || []).join(',')
    }))
  } catch {
    formFields.value = []
  }
  try {
    const config = JSON.parse(row.nodeConfig || '{}')
    const middle = (config.nodes || []).filter((n: any) => n.type === 'approval' || n.type === 'cc')
    nodes.value = middle.map((n: any) => {
      uid++
      return {
        uid: `${n.id}_${uid}`,
        id: n.id,
        type: n.type,
        name: n.name,
        assigneeType: n.assigneeType || 'role',
        assigneeIds: n.assigneeIds || [],
        mode: n.mode || 'OR',
        condition: n.condition || ''
      }
    })
  } catch {
    nodes.value = []
  }
  dialogVisible.value = true
}

function buildPayload() {
  const fields = formFields.value
    .filter((f) => f.key && f.label)
    .map((f) => ({
      key: f.key,
      label: f.label,
      type: f.type,
      required: !!f.required,
      options:
        f.type === 'select'
          ? (f.optionsText || '').split(/[,，]/).map((s: string) => s.trim()).filter(Boolean)
          : undefined
    }))
  const middle = nodes.value.map((n, index) => ({
    id: n.id || `n${index + 1}`,
    type: n.type,
    name: n.name,
    assigneeType: n.assigneeType,
    assigneeIds: n.assigneeIds || [],
    mode: n.mode || 'OR',
    condition: n.condition || ''
  }))
  const payloadNodes = [
    { id: 'start', type: 'start', name: '开始' },
    ...middle,
    { id: 'end', type: 'end', name: '结束' }
  ]
  return {
    id: form.id,
    name: form.name,
    code: form.code,
    category: form.category,
    remark: form.remark,
    formConfig: JSON.stringify(fields),
    nodeConfig: JSON.stringify({ nodes: payloadNodes })
  }
}

async function save() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  for (const node of nodes.value) {
    if (!node.name) {
      ElMessage.warning('请填写节点名称')
      return
    }
    if (!node.assigneeIds?.length) {
      ElMessage.warning(`节点「${node.name}」未选择处理人`)
      return
    }
  }
  saving.value = true
  try {
    const payload = buildPayload()
    if (payload.id) {
      await service.put('/wf/definitions', payload)
    } else {
      await service.post('/wf/definitions', payload)
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function publish(row: any) {
  await ElMessageBox.confirm(`确认发布流程「${row.name}」吗？发布后即可发起。`, '提示', { type: 'warning' })
  await service.post(`/wf/definitions/${row.id}/publish`)
  ElMessage.success('已发布')
  load()
}

async function unpublish(row: any) {
  await ElMessageBox.confirm(`确认下线流程「${row.name}」吗？下线后不能再发起新流程。`, '提示', { type: 'warning' })
  await service.post(`/wf/definitions/${row.id}/unpublish`)
  ElMessage.success('已下线')
  load()
}

async function remove(row: any) {
  await ElMessageBox.confirm(`确认删除流程「${row.name}」吗？`, '提示', { type: 'warning' })
  await service.delete(`/wf/definitions/${row.id}`)
  ElMessage.success('删除成功')
  load()
}

onMounted(async () => {
  load()
  const userRes: any = await service.get('/common/user-options')
  userOptions.value = userRes.data || []
  const roleRes: any = await service.get('/common/role-options')
  roleOptions.value = roleRes.data || []
})
</script>

<style scoped>
.hint {
  color: #909399;
  font-size: 12.5px;
  margin-bottom: 10px;
}

.basic-form {
  padding-top: 6px;
}

.add-btn {
  margin-top: 10px;
}

.flow-start-end {
  display: flex;
  justify-content: center;
  margin: 8px 0;
}

.node-card {
  border: 1px solid #e9eef6;
  border-radius: 10px;
  padding: 12px 14px;
  margin: 8px 0;
  background: #f8fafc;
}

.node-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8px;
}

.field-label {
  font-size: 12px;
  color: #909399;
  margin-bottom: 4px;
}

.mt10 {
  margin-top: 10px;
}

.add-buttons {
  display: flex;
  justify-content: center;
  gap: 10px;
  margin-top: 8px;
}
</style>