<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="用户名 / 昵称 / 手机号" clearable style="width: 220px" @keyup.enter="load" />
      <el-tree-select
        v-model="query.deptId"
        :data="deptTree"
        :props="{ label: 'name', children: 'children' }"
        node-key="id"
        check-strictly
        clearable
        placeholder="所属部门"
        style="width: 180px"
        @change="load"
      />
      <el-select v-model="query.status" clearable placeholder="状态" style="width: 120px" @change="load">
        <el-option label="正常" :value="1" />
        <el-option label="停用" :value="0" />
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
      <el-button @click="resetQuery">重置</el-button>
      <div class="spacer"></div>
      <el-button v-perm="'system:user:add'" type="primary" icon="Plus" @click="openCreate">新增用户</el-button>
      <el-button v-perm="'data:task:list'" icon="Download" @click="exportUsers">导出用户</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="username" label="用户名" width="120" />
      <el-table-column prop="nickname" label="昵称" width="110" />
      <el-table-column prop="deptName" label="部门" width="120" />
      <el-table-column prop="roleNames" label="角色" min-width="140" />
      <el-table-column prop="phone" label="手机号" width="130" />
      <el-table-column prop="email" label="邮箱" min-width="160" />
      <el-table-column label="状态" width="80" align="center">
        <template #default="{ row }">
          <el-switch
            :model-value="row.status === 1"
            :disabled="row.id === 1"
            @change="(v: boolean) => toggleStatus(row, v)"
          />
        </template>
      </el-table-column>
      <el-table-column prop="lastLoginTime" label="最近登录" width="165" />
      <el-table-column prop="createTime" label="创建时间" width="165" />
      <el-table-column label="操作" width="230" fixed="right">
        <template #default="{ row }">
          <el-button v-perm="'system:user:edit'" link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button v-perm="'system:user:reset'" link type="warning" @click="openReset(row)">重置密码</el-button>
          <el-button v-perm="'system:user:delete'" link type="danger" :disabled="row.id === 1" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :total="total"
        :page-sizes="[10, 20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        @current-change="load"
        @size-change="load"
      />
    </div>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑用户' : '新增用户'" width="560px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="用户名" prop="username">
              <el-input v-model="form.username" :disabled="!!form.id" placeholder="登录账号" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="昵称" prop="nickname">
              <el-input v-model="form.nickname" placeholder="显示名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="部门">
              <el-tree-select
                v-model="form.deptId"
                :data="deptTree"
                :props="{ label: 'name', children: 'children' }"
                node-key="id"
                check-strictly
                clearable
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="角色">
              <el-select v-model="form.roleIds" multiple clearable style="width: 100%">
                <el-option v-for="role in roles" :key="role.id" :label="role.name" :value="role.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="手机号">
              <el-input v-model="form.phone" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="邮箱">
              <el-input v-model="form.email" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="性别">
              <el-select v-model="form.sex" style="width: 100%">
                <el-option label="男" :value="0" />
                <el-option label="女" :value="1" />
                <el-option label="未知" :value="2" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-switch v-model="form.status" :active-value="1" :inactive-value="0" />
            </el-form-item>
          </el-col>
          <el-col v-if="!form.id" :span="24">
            <el-form-item label="初始密码">
              <el-input v-model="form.password" placeholder="留空使用系统初始密码 admin123" show-password />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input v-model="form.remark" type="textarea" :rows="2" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="resetVisible" title="重置密码" width="380px">
      <el-form label-width="80px">
        <el-form-item label="新密码">
          <el-input v-model="resetPassword" show-password placeholder="至少 6 位" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resetVisible = false">取消</el-button>
        <el-button type="primary" @click="doReset">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import service from '@/api/request'
import { useUserStore } from '@/stores/user'

const store = useUserStore()
const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const deptTree = ref<any[]>([])
const roles = ref<any[]>([])
const query = reactive({ keyword: '', deptId: null as any, status: null as any, page: 1, size: 10 })

const dialogVisible = ref(false)
const formRef = ref()
const emptyForm = () => ({
  id: null as any,
  username: '',
  nickname: '',
  deptId: null as any,
  roleIds: [] as any[],
  phone: '',
  email: '',
  sex: 2,
  status: 1,
  password: '',
  remark: ''
})
const form = reactive<any>(emptyForm())
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' }]
}

const resetVisible = ref(false)
const resetPassword = ref('')
const resetUserId = ref(0)

async function load() {
  loading.value = true
  try {
    const res: any = await service.get('/system/users', { params: query })
    rows.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  query.keyword = ''
  query.deptId = null
  query.status = null
  query.page = 1
  load()
}

function openCreate() {
  Object.assign(form, emptyForm())
  dialogVisible.value = true
}

function openEdit(row: any) {
  Object.assign(form, emptyForm(), {
    ...row,
    roleIds: row.roleIds || []
  })
  dialogVisible.value = true
}

async function save() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    if (form.id) {
      await service.put('/system/users', form)
    } else {
      await service.post('/system/users', form)
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: any, value: boolean) {
  await service.put(`/system/users/${row.id}/status`, { status: value ? 1 : 0 })
  ElMessage.success('状态已更新')
  load()
}

function openReset(row: any) {
  resetUserId.value = row.id
  resetPassword.value = ''
  resetVisible.value = true
}

async function doReset() {
  if (!resetPassword.value || resetPassword.value.length < 6) {
    ElMessage.warning('密码至少 6 位')
    return
  }
  await service.put(`/system/users/${resetUserId.value}/password`, { password: resetPassword.value })
  ElMessage.success('密码已重置')
  resetVisible.value = false
}

async function remove(row: any) {
  await ElMessageBox.confirm(`确认删除用户「${row.nickname}」吗？`, '提示', { type: 'warning' })
  await service.delete('/system/users', { params: { ids: row.id } })
  ElMessage.success('删除成功')
  load()
}

async function exportUsers() {
  await service.post('/data/export/users')
  ElMessage.success('导出任务已提交，请到「数据批处理 → 异步任务」查看结果')
}

onMounted(async () => {
  load()
  const deptRes: any = await service.get('/common/dept-tree')
  deptTree.value = deptRes.data || []
  const roleRes: any = await service.get('/common/role-options')
  roles.value = roleRes.data || []
})
</script>