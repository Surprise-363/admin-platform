<template>
  <el-row :gutter="14">
    <el-col :xs="24" :md="10">
      <div class="page-card">
        <div class="toolbar">
          <el-input v-model="typeQuery.keyword" placeholder="字典名称 / 类型" clearable style="width: 180px" @keyup.enter="loadTypes" />
          <el-button type="primary" @click="loadTypes">查询</el-button>
          <div class="spacer"></div>
          <el-button v-perm="'system:dict:add'" type="primary" icon="Plus" @click="openTypeCreate">新增字典</el-button>
        </div>
        <el-table v-loading="typeLoading" :data="types" border highlight-current-row @current-change="selectType">
          <el-table-column prop="name" label="字典名称" width="130" />
          <el-table-column prop="type" label="字典类型" min-width="140" />
          <el-table-column label="状态" width="80" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '正常' : '停用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="130">
            <template #default="{ row }">
              <el-button v-perm="'system:dict:edit'" link type="primary" @click.stop="openTypeEdit(row)">编辑</el-button>
              <el-button v-perm="'system:dict:delete'" link type="danger" @click.stop="removeType(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination
            v-model:current-page="typeQuery.page"
            v-model:page-size="typeQuery.size"
            :total="typeTotal"
            layout="total, prev, pager, next"
            @current-change="loadTypes"
          />
        </div>
      </div>
    </el-col>

    <el-col :xs="24" :md="14">
      <div class="page-card">
        <div class="toolbar">
          <span class="current-type">当前字典：{{ currentType?.name || '未选择' }}</span>
          <div class="spacer"></div>
          <el-button v-perm="'system:dict:add'" type="primary" icon="Plus" :disabled="!currentType" @click="openDataCreate">新增数据</el-button>
        </div>
        <el-empty v-if="!currentType" description="请选择左侧字典类型" :image-size="80" />
        <template v-else>
          <el-table v-loading="dataLoading" :data="dictData" border>
            <el-table-column prop="label" label="标签" width="140" />
            <el-table-column prop="value" label="键值" width="120" />
            <el-table-column label="样式" width="100" align="center">
              <template #default="{ row }">
                <el-tag v-if="row.tag" size="small" :type="row.tag">{{ row.tag }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="sort" label="排序" width="70" align="center" />
            <el-table-column label="状态" width="80" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '正常' : '停用' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="140">
              <template #default="{ row }">
                <el-button v-perm="'system:dict:edit'" link type="primary" @click="openDataEdit(row)">编辑</el-button>
                <el-button v-perm="'system:dict:delete'" link type="danger" @click="removeData(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </template>
      </div>
    </el-col>
  </el-row>

  <el-dialog v-model="typeDialog" :title="typeForm.id ? '编辑字典' : '新增字典'" width="460px" destroy-on-close>
    <el-form ref="typeFormRef" :model="typeForm" :rules="typeRules" label-width="90px">
      <el-form-item label="字典名称" prop="name">
        <el-input v-model="typeForm.name" />
      </el-form-item>
      <el-form-item label="字典类型" prop="type">
        <el-input v-model="typeForm.type" placeholder="如 sys_user_sex" />
      </el-form-item>
      <el-form-item label="状态">
        <el-switch v-model="typeForm.status" :active-value="1" :inactive-value="0" />
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="typeForm.remark" type="textarea" :rows="2" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="typeDialog = false">取消</el-button>
      <el-button type="primary" @click="saveType">保存</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="dataDialog" :title="dataForm.id ? '编辑字典数据' : '新增字典数据'" width="460px" destroy-on-close>
    <el-form ref="dataFormRef" :model="dataForm" :rules="dataRules" label-width="90px">
      <el-form-item label="标签" prop="label">
        <el-input v-model="dataForm.label" />
      </el-form-item>
      <el-form-item label="键值" prop="value">
        <el-input v-model="dataForm.value" />
      </el-form-item>
      <el-form-item label="样式">
        <el-select v-model="dataForm.tag" clearable style="width: 100%">
          <el-option label="primary" value="primary" />
          <el-option label="success" value="success" />
          <el-option label="warning" value="warning" />
          <el-option label="danger" value="danger" />
          <el-option label="info" value="info" />
        </el-select>
      </el-form-item>
      <el-form-item label="排序">
        <el-input-number v-model="dataForm.sort" :min="0" style="width: 100%" />
      </el-form-item>
      <el-form-item label="状态">
        <el-switch v-model="dataForm.status" :active-value="1" :inactive-value="0" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="dataDialog = false">取消</el-button>
      <el-button type="primary" @click="saveData">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import service from '@/api/request'

const types = ref<any[]>([])
const typeTotal = ref(0)
const typeLoading = ref(false)
const typeQuery = reactive({ keyword: '', page: 1, size: 10 })
const currentType = ref<any>(null)
const dictData = ref<any[]>([])
const dataLoading = ref(false)

const typeDialog = ref(false)
const typeFormRef = ref()
const typeForm = reactive<any>({ id: null, name: '', type: '', status: 1, remark: '' })
const typeRules = {
  name: [{ required: true, message: '请输入字典名称', trigger: 'blur' }],
  type: [{ required: true, message: '请输入字典类型', trigger: 'blur' }]
}

const dataDialog = ref(false)
const dataFormRef = ref()
const dataForm = reactive<any>({ id: null, dictType: '', label: '', value: '', tag: '', sort: 0, status: 1 })
const dataRules = {
  label: [{ required: true, message: '请输入标签', trigger: 'blur' }],
  value: [{ required: true, message: '请输入键值', trigger: 'blur' }]
}

async function loadTypes() {
  typeLoading.value = true
  try {
    const res: any = await service.get('/system/dicts/types', { params: typeQuery })
    types.value = res.data.records
    typeTotal.value = res.data.total
    if (!currentType.value && types.value.length) {
      selectType(types.value[0])
    }
  } finally {
    typeLoading.value = false
  }
}

async function selectType(row: any) {
  currentType.value = row
  await loadData()
}

async function loadData() {
  if (!currentType.value) return
  dataLoading.value = true
  try {
    const res: any = await service.get('/system/dicts/data', { params: { dictType: currentType.value.type } })
    dictData.value = res.data || []
  } finally {
    dataLoading.value = false
  }
}

function openTypeCreate() {
  Object.assign(typeForm, { id: null, name: '', type: '', status: 1, remark: '' })
  typeDialog.value = true
}

function openTypeEdit(row: any) {
  Object.assign(typeForm, row)
  typeDialog.value = true
}

async function saveType() {
  const valid = await typeFormRef.value?.validate().catch(() => false)
  if (!valid) return
  if (typeForm.id) {
    await service.put('/system/dicts/types', typeForm)
  } else {
    await service.post('/system/dicts/types', typeForm)
  }
  ElMessage.success('保存成功')
  typeDialog.value = false
  loadTypes()
}

async function removeType(row: any) {
  await ElMessageBox.confirm(`确认删除字典「${row.name}」及其数据吗？`, '提示', { type: 'warning' })
  await service.delete(`/system/dicts/types/${row.id}`)
  ElMessage.success('删除成功')
  if (currentType.value?.id === row.id) {
    currentType.value = null
    dictData.value = []
  }
  loadTypes()
}

function openDataCreate() {
  Object.assign(dataForm, { id: null, dictType: currentType.value.type, label: '', value: '', tag: '', sort: 0, status: 1 })
  dataDialog.value = true
}

function openDataEdit(row: any) {
  Object.assign(dataForm, row)
  dataDialog.value = true
}

async function saveData() {
  const valid = dataFormRef.value?.validate().catch(() => false)
  if (!(await valid)) return
  if (dataForm.id) {
    await service.put('/system/dicts/data', dataForm)
  } else {
    await service.post('/system/dicts/data', dataForm)
  }
  ElMessage.success('保存成功')
  dataDialog.value = false
  loadData()
}

async function removeData(row: any) {
  await ElMessageBox.confirm(`确认删除「${row.label}」吗？`, '提示', { type: 'warning' })
  await service.delete(`/system/dicts/data/${row.id}`)
  ElMessage.success('删除成功')
  loadData()
}

onMounted(loadTypes)
</script>

<style scoped>
.current-type {
  color: #606266;
  font-weight: 600;
}
</style>