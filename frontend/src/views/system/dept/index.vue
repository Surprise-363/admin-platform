<template>
  <div class="page-card">
    <div class="toolbar">
      <el-button v-perm="'system:dept:add'" type="primary" icon="Plus" @click="openCreate(0)">新增顶级部门</el-button>
      <div class="spacer"></div>
      <el-button icon="Refresh" @click="load">刷新</el-button>
    </div>

    <el-table v-loading="loading" :data="tree" row-key="id" border default-expand-all :tree-props="{ children: 'children' }">
      <el-table-column prop="name" label="部门名称" min-width="200" />
      <el-table-column prop="leader" label="负责人" width="120" />
      <el-table-column prop="phone" label="联系电话" width="150" />
      <el-table-column prop="orderNum" label="排序" width="80" align="center" />
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? '正常' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="170" />
      <el-table-column label="操作" width="230" fixed="right">
        <template #default="{ row }">
          <el-button v-perm="'system:dept:add'" link type="primary" @click="openCreate(row.id)">新增子级</el-button>
          <el-button v-perm="'system:dept:edit'" link type="warning" @click="openEdit(row)">编辑</el-button>
          <el-button v-perm="'system:dept:delete'" link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑部门' : '新增部门'" width="520px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="上级部门">
          <el-tree-select
            v-model="form.parentId"
            :data="parentOptions"
            :props="{ label: 'name', children: 'children' }"
            node-key="id"
            check-strictly
            clearable
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="部门名称" prop="name">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="负责人">
              <el-input v-model="form.leader" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话">
              <el-input v-model="form.phone" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="排序">
              <el-input-number v-model="form.orderNum" :min="0" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-switch v-model="form.status" :active-value="1" :inactive-value="0" />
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
import { ElMessage, ElMessageBox } from 'element-plus'
import service from '@/api/request'

const loading = ref(false)
const saving = ref(false)
const tree = ref<any[]>([])
const dialogVisible = ref(false)
const formRef = ref()
const emptyForm = () => ({
  id: null as any,
  parentId: 0,
  name: '',
  leader: '',
  phone: '',
  orderNum: 0,
  status: 1
})
const form = reactive<any>(emptyForm())
const rules = { name: [{ required: true, message: '请输入部门名称', trigger: 'blur' }] }
const parentOptions = computed(() => [{ id: 0, name: '顶级部门', children: tree.value }])

async function load() {
  loading.value = true
  try {
    const res: any = await service.get('/system/depts/tree')
    tree.value = res.data || []
  } finally {
    loading.value = false
  }
}

function openCreate(parentId: number) {
  Object.assign(form, emptyForm(), { parentId })
  dialogVisible.value = true
}

function openEdit(row: any) {
  Object.assign(form, emptyForm(), row)
  form.parentId = row.parentId || 0
  dialogVisible.value = true
}

async function save() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    const payload = { ...form, parentId: form.parentId || 0 }
    if (payload.id) {
      await service.put('/system/depts', payload)
    } else {
      await service.post('/system/depts', payload)
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function remove(row: any) {
  await ElMessageBox.confirm(`确认删除部门「${row.name}」吗？`, '提示', { type: 'warning' })
  await service.delete(`/system/depts/${row.id}`)
  ElMessage.success('删除成功')
  load()
}

onMounted(load)
</script>