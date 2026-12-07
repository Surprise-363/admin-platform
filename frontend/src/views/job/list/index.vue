<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="任务名称 / 处理器" clearable style="width: 220px" @keyup.enter="load" />
      <el-select v-model="query.status" clearable placeholder="状态" style="width: 120px" @change="load">
        <el-option label="运行中" :value="1" />
        <el-option label="已暂停" :value="0" />
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
      <div class="spacer"></div>
      <el-button v-perm="'job:add'" type="primary" icon="Plus" @click="openCreate">新增任务</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="name" label="任务名称" min-width="180" />
      <el-table-column prop="handler" label="处理器" width="100" />
      <el-table-column prop="cron" label="Cron" width="150" />
      <el-table-column label="分片" width="70" align="center">
        <template #default="{ row }">{{ row.shardTotal }}</template>
      </el-table-column>
      <el-table-column label="重试" width="70" align="center">
        <template #default="{ row }">{{ row.retryTimes }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-switch
            :model-value="row.status === 1"
            @change="(v: boolean) => toggleStatus(row, v)"
          />
        </template>
      </el-table-column>
      <el-table-column prop="remark" label="说明" min-width="200" show-overflow-tooltip />
      <el-table-column label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button v-perm="'job:trigger'" link type="success" @click="trigger(row)">执行</el-button>
          <el-button v-perm="'job:edit'" link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button v-perm="'job:log:list'" link @click="viewLogs(row)">日志</el-button>
          <el-button v-perm="'job:delete'" link type="danger" @click="remove(row)">删除</el-button>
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑任务' : '新增任务'" width="640px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="任务名称" prop="name">
              <el-input v-model="form.name" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="处理器" prop="handler">
              <el-select v-model="form.handler" style="width: 100%">
                <el-option
                  v-for="item in handlers"
                  :key="item.key"
                  :label="`${item.key} - ${item.description}`"
                  :value="item.key"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="Cron 表达式" prop="cron">
              <el-input v-model="form.cron" placeholder="秒 分 时 日 月 周，例如 0 0/5 * * * ?" />
              <div class="form-hint">Spring Cron 6 段格式；示例：0 0/5 * * * ?（每 5 分钟）、0 30 2 * * ?（每天 2:30）</div>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="分片数">
              <el-input-number v-model="form.shardTotal" :min="1" :max="64" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="重试次数">
              <el-input-number v-model="form.retryTimes" :min="0" :max="5" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="状态">
              <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="运行" inactive-text="暂停" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="参数(JSON)" prop="params">
              <el-input v-model="form.params" type="textarea" :rows="4" class="mono" :placeholder="paramsHint" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="说明">
              <el-input v-model="form.remark" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import service from '@/api/request'

const router = useRouter()
const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const handlers = ref<any[]>([])
const query = reactive({ keyword: '', status: null as any, page: 1, size: 10 })

const dialogVisible = ref(false)
const formRef = ref()
const emptyForm = () => ({
  id: null as any,
  name: '',
  handler: 'demo',
  params: '{}',
  cron: '0 */5 * * * ?',
  shardTotal: 1,
  retryTimes: 0,
  status: 0,
  remark: ''
})
const form = reactive<any>(emptyForm())
const rules = {
  name: [{ required: true, message: '请输入任务名称', trigger: 'blur' }],
  handler: [{ required: true, message: '请选择处理器', trigger: 'change' }],
  cron: [{ required: true, message: '请输入 Cron 表达式', trigger: 'blur' }],
  params: [
    {
      validator: (_rule: any, value: string, callback: any) => {
        if (value) {
          try {
            JSON.parse(value)
          } catch {
            callback(new Error('参数必须是合法的 JSON'))
            return
          }
        }
        callback()
      },
      trigger: 'blur'
    }
  ]
}

const paramsHint = computed(() => {
  const hints: Record<string, string> = {
    demo: '{"failRate":0}  failRate 为模拟失败概率，0~1',
    http: '{"url":"https://example.com/health","method":"GET","timeoutSeconds":10}',
    sql: '{"sql":"UPDATE sys_config SET config_value=config_value WHERE id=1"}'
  }
  return hints[form.handler] || '{}'
})

async function load() {
  loading.value = true
  try {
    const res: any = await service.get('/job/definitions', { params: query })
    rows.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, emptyForm())
  dialogVisible.value = true
}

function openEdit(row: any) {
  Object.assign(form, emptyForm(), row)
  dialogVisible.value = true
}

async function save() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    if (form.id) {
      await service.put('/job/definitions', form)
    } else {
      await service.post('/job/definitions', form)
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: any, value: boolean) {
  await service.put(`/job/definitions/${row.id}/status`, { status: value ? 1 : 0 })
  ElMessage.success(value ? '任务已启动' : '任务已暂停')
  load()
}

async function trigger(row: any) {
  await ElMessageBox.confirm(`确认立即执行任务「${row.name}」吗？`, '提示', { type: 'info' })
  await service.post(`/job/definitions/${row.id}/trigger`)
  ElMessage.success('已触发执行，可在执行日志中查看结果')
}

async function remove(row: any) {
  await ElMessageBox.confirm(`确认删除任务「${row.name}」吗？`, '提示', { type: 'warning' })
  await service.delete('/job/definitions', { params: { ids: row.id } })
  ElMessage.success('删除成功')
  load()
}

function viewLogs(row: any) {
  router.push({ path: '/job/log', query: { jobId: row.id, keyword: row.name } })
}

onMounted(async () => {
  load()
  const res: any = await service.get('/job/definitions/handlers')
  handlers.value = res.data || []
})
</script>

<style scoped>
.form-hint {
  font-size: 12px;
  color: #909399;
  line-height: 1.5;
  margin-top: 4px;
}
</style>