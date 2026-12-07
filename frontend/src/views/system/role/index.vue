<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="角色名称 / 编码" clearable style="width: 220px" @keyup.enter="load" />
      <el-button type="primary" @click="load">查询</el-button>
      <div class="spacer"></div>
      <el-button v-perm="'system:role:add'" type="primary" icon="Plus" @click="openCreate">新增角色</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="name" label="角色名称" width="140" />
      <el-table-column prop="code" label="角色编码" width="130" />
      <el-table-column label="数据范围" width="140">
        <template #default="{ row }">{{ scopeLabel(row.dataScope) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="80" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? '正常' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="remark" label="备注" min-width="180" />
      <el-table-column prop="createTime" label="创建时间" width="165" />
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button v-perm="'system:role:edit'" link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button v-perm="'system:role:assign'" link type="warning" @click="openAssign(row)">分配权限</el-button>
          <el-button v-perm="'system:role:delete'" link type="danger" :disabled="row.code === 'admin'" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        @current-change="load"
        @size-change="load"
      />
    </div>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑角色' : '新增角色'" width="520px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="角色名称" prop="name">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="角色编码" prop="code">
          <el-input v-model="form.code" :disabled="form.code === 'admin'" placeholder="如 finance、auditor" />
        </el-form-item>
        <el-form-item label="数据范围">
          <el-select v-model="form.dataScope" style="width: 100%">
            <el-option label="全部数据" :value="1" />
            <el-option label="本部门数据" :value="2" />
            <el-option label="本部门及以下" :value="3" />
            <el-option label="仅本人数据" :value="4" />
          </el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sort" :min="0" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="assignVisible" title="分配权限" width="480px" destroy-on-close>
      <div class="assign-head">
        <span>角色：{{ assignRole.name }}（{{ assignRole.code }}）</span>
        <el-checkbox v-model="expandAll" @change="toggleExpand">展开全部</el-checkbox>
      </div>
      <el-tree
        ref="treeRef"
        :data="menuTree"
        node-key="id"
        show-checkbox
        default-expand-all
        :props="{ label: 'name', children: 'children' }"
        class="menu-tree"
      >
        <template #default="{ data }">
          <span>
            {{ data.name }}
            <el-tag v-if="data.type === 'F'" size="small" type="info" class="ml6">按钮</el-tag>
          </span>
        </template>
      </el-tree>
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" @click="saveAssign">保存权限</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import service from '@/api/request'

const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive({ keyword: '', page: 1, size: 10 })

const dialogVisible = ref(false)
const formRef = ref()
const emptyForm = () => ({
  id: null as any,
  name: '',
  code: '',
  dataScope: 1,
  sort: 0,
  status: 1,
  remark: ''
})
const form = reactive<any>(emptyForm())
const rules = {
  name: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
  code: [{ required: true, message: '请输入角色编码', trigger: 'blur' }]
}

const assignVisible = ref(false)
const assignRole = reactive<any>({})
const treeRef = ref()
const menuTree = ref<any[]>([])
const expandAll = ref(true)

function scopeLabel(scope: number) {
  return { 1: '全部数据', 2: '本部门数据', 3: '本部门及以下', 4: '仅本人数据' }[scope] || '全部数据'
}

async function load() {
  loading.value = true
  try {
    const res: any = await service.get('/system/roles', { params: query })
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
      await service.put('/system/roles', form)
    } else {
      await service.post('/system/roles', form)
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function loadMenuTree() {
  if (menuTree.value.length) return
  const res: any = await service.get('/system/menus/tree')
  menuTree.value = res.data || []
}

async function openAssign(row: any) {
  await loadMenuTree()
  const detail: any = await service.get(`/system/roles/${row.id}`)
  Object.assign(assignRole, detail.data)
  assignVisible.value = true
  await nextTick()
  const leafIds = new Set<number>()
  const collect = (nodes: any[]) => {
    for (const node of nodes || []) {
      if (node.children?.length) {
        collect(node.children)
      } else {
        leafIds.add(node.id)
      }
    }
  }
  collect(menuTree.value)
  const keys = (detail.data.menuIds || []).filter((id: number) => leafIds.has(id))
  treeRef.value?.setCheckedKeys(keys)
}

function toggleExpand(value: boolean) {
  const nodes = treeRef.value?.store?.nodesMap || {}
  Object.values(nodes).forEach((node: any) => {
    node.expanded = value
  })
}

async function saveAssign() {
  const checked = treeRef.value?.getCheckedKeys() || []
  const halfChecked = treeRef.value?.getHalfCheckedKeys() || []
  await service.put('/system/roles', {
    ...assignRole,
    menuIds: Array.from(new Set([...checked, ...halfChecked]))
  })
  ElMessage.success('权限已更新，相关用户重新登录后生效')
  assignVisible.value = false
}

async function remove(row: any) {
  await ElMessageBox.confirm(`确认删除角色「${row.name}」吗？`, '提示', { type: 'warning' })
  await service.delete('/system/roles', { params: { ids: row.id } })
  ElMessage.success('删除成功')
  load()
}

onMounted(load)
</script>

<style scoped>
.assign-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 10px;
  color: #606266;
}

.menu-tree {
  max-height: 420px;
  overflow: auto;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 8px;
}

.ml6 {
  margin-left: 6px;
}
</style>