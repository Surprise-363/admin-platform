<template>
  <div class="page-card">
    <div class="toolbar">
      <el-button v-perm="'system:menu:add'" type="primary" icon="Plus" @click="openCreate(0)">新增顶级菜单</el-button>
      <div class="spacer"></div>
      <el-button icon="Refresh" @click="load">刷新</el-button>
    </div>

    <el-table
      v-loading="loading"
      :data="tree"
      row-key="id"
      border
      default-expand-all
      :tree-props="{ children: 'children' }"
    >
      <el-table-column prop="name" label="菜单名称" min-width="180" />
      <el-table-column label="类型" width="80" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="typeTag(row.type)">{{ typeLabel(row.type) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="path" label="路由地址" min-width="150" />
      <el-table-column prop="component" label="组件路径" min-width="170" />
      <el-table-column prop="perms" label="权限标识" min-width="160" />
      <el-table-column prop="icon" label="图标" width="110" />
      <el-table-column prop="sort" label="排序" width="70" align="center" />
      <el-table-column label="显示" width="70" align="center">
        <template #default="{ row }">{{ row.visible === 1 ? '是' : '否' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="80" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? '正常' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button v-if="row.type !== 'F'" v-perm="'system:menu:add'" link type="primary" @click="openCreate(row.id)">新增子级</el-button>
          <el-button v-perm="'system:menu:edit'" link type="warning" @click="openEdit(row)">编辑</el-button>
          <el-button v-perm="'system:menu:delete'" link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑菜单' : '新增菜单'" width="600px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="上级菜单">
          <el-tree-select
            v-model="form.parentId"
            :data="parentOptions"
            :props="{ label: 'name', children: 'children' }"
            node-key="id"
            check-strictly
            clearable
            placeholder="不选则为顶级菜单"
            style="width: 100%"
          />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="菜单类型" prop="type">
              <el-radio-group v-model="form.type">
                <el-radio-button value="M">目录</el-radio-button>
                <el-radio-button value="C">菜单</el-radio-button>
                <el-radio-button value="F">按钮</el-radio-button>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="菜单名称" prop="name">
              <el-input v-model="form.name" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="排序">
              <el-input-number v-model="form.sort" :min="0" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="图标">
              <el-input v-model="form.icon" placeholder="Element Plus 图标名，如 Setting" />
            </el-form-item>
          </el-col>
          <el-col v-if="form.type !== 'F'" :span="12">
            <el-form-item label="路由地址" prop="path">
              <el-input v-model="form.path" placeholder="/system/xxx" />
            </el-form-item>
          </el-col>
          <el-col v-if="form.type === 'C'" :span="12">
            <el-form-item label="组件路径" prop="component">
              <el-input v-model="form.component" placeholder="system/xxx/index" />
            </el-form-item>
          </el-col>
          <el-col v-if="form.type !== 'M'" :span="12">
            <el-form-item label="权限标识">
              <el-input v-model="form.perms" placeholder="system:xxx:list" />
            </el-form-item>
          </el-col>
          <el-col v-if="form.type !== 'F'" :span="12">
            <el-form-item label="显示">
              <el-switch v-model="form.visible" :active-value="1" :inactive-value="0" />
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
  type: 'C',
  path: '',
  component: '',
  perms: '',
  icon: '',
  sort: 0,
  visible: 1,
  status: 1
})
const form = reactive<any>(emptyForm())
const rules = {
  name: [{ required: true, message: '请输入菜单名称', trigger: 'blur' }],
  type: [{ required: true, message: '请选择类型', trigger: 'change' }]
}

const parentOptions = computed(() => [{ id: 0, name: '顶级菜单', children: tree.value }])

function typeLabel(type: string) {
  return { M: '目录', C: '菜单', F: '按钮' }[type] || type
}

function typeTag(type: string) {
  return type === 'M' ? 'warning' : type === 'C' ? 'primary' : 'info'
}

async function load() {
  loading.value = true
  try {
    const res: any = await service.get('/system/menus/tree')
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
      await service.put('/system/menus', payload)
    } else {
      await service.post('/system/menus', payload)
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function remove(row: any) {
  await ElMessageBox.confirm(`确认删除菜单「${row.name}」吗？`, '提示', { type: 'warning' })
  await service.delete(`/system/menus/${row.id}`)
  ElMessage.success('删除成功')
  load()
}

onMounted(load)
</script>