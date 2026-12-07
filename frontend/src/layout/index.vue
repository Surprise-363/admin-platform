<template>
  <div class="shell">
    <aside class="sidebar" :class="{ collapsed }">
      <div class="brand">
        <div class="brand-mark">
          <el-icon :size="19"><Platform /></el-icon>
        </div>
        <div v-if="!collapsed" class="brand-text">
          <div class="brand-name">通用后台管理</div>
          <div class="brand-sub">ADMIN PLATFORM</div>
        </div>
      </div>

      <el-scrollbar class="menu-scroll">
        <el-menu
          :default-active="route.path"
          :collapse="collapsed"
          router
          :collapse-transition="false"
          class="side-menu"
        >
          <template v-for="menu in store.menus" :key="menu.id">
            <el-sub-menu v-if="menu.type === 'M'" :index="menu.path">
              <template #title>
                <el-icon><component :is="menu.icon || 'Menu'" /></el-icon>
                <span>{{ menu.name }}</span>
              </template>
              <el-menu-item v-for="child in menu.children || []" :key="child.id" :index="child.path">
                <span class="sub-dot"></span>
                <span>{{ child.name }}</span>
              </el-menu-item>
            </el-sub-menu>
            <el-menu-item v-else :index="menu.path">
              <el-icon><component :is="menu.icon || 'Odometer'" /></el-icon>
              <span>{{ menu.name }}</span>
            </el-menu-item>
          </template>
        </el-menu>
      </el-scrollbar>

      <div v-if="!collapsed" class="sidebar-foot">
        <span class="online-dot"></span>
        <span class="foot-text">系统运行中</span>
        <span class="foot-ver">v1.0</span>
      </div>
    </aside>

    <div class="workspace">
      <header class="topbar">
        <div class="topbar-left">
          <button class="icon-btn" @click="collapsed = !collapsed">
            <el-icon :size="18"><Expand v-if="collapsed" /><Fold v-else /></el-icon>
          </button>
          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="{ path: '/dashboard' }">首页</el-breadcrumb-item>
            <el-breadcrumb-item v-if="route.meta.title">{{ route.meta.title }}</el-breadcrumb-item>
          </el-breadcrumb>
        </div>
        <div class="topbar-right">
          <div class="clock">
            <span class="clock-time">{{ clockTime }}</span>
            <span class="clock-date">{{ clockDate }}</span>
          </div>
          <span class="divider-line"></span>
          <span class="role-pill">{{ roleNames || '用户' }}</span>
          <el-dropdown @command="handleCommand">
            <div class="user-chip">
              <span class="avatar">{{ avatarText }}</span>
              <span class="user-name">{{ store.userInfo.nickname || store.userInfo.username || '用户' }}</span>
              <el-icon :size="12"><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="password">修改密码</el-dropdown-item>
                <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="content">
        <div v-if="route.path !== '/dashboard'" class="page-heading">
          <div>
            <div class="page-kicker">{{ kicker }}</div>
            <h1 class="page-title-lg">{{ route.meta.title }}</h1>
          </div>
          <div class="page-meta">
            <span class="status-pill"><span class="online-dot"></span>运行中</span>
            <span class="page-path mono">{{ route.path }}</span>
          </div>
        </div>

        <router-view v-slot="{ Component }">
          <transition name="page" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </main>
    </div>
  </div>

  <el-dialog v-model="pwdVisible" title="修改密码" width="420px" destroy-on-close>
    <el-form :model="pwdForm" label-width="90px">
      <el-form-item label="原密码">
        <el-input v-model="pwdForm.oldPassword" type="password" show-password />
      </el-form-item>
      <el-form-item label="新密码">
        <el-input v-model="pwdForm.newPassword" type="password" show-password />
      </el-form-item>
      <el-form-item label="确认密码">
        <el-input v-model="pwdForm.confirm" type="password" show-password />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="pwdVisible = false">取消</el-button>
      <el-button type="primary" @click="changePassword">确定</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import service from '@/api/request'

const store = useUserStore()
const route = useRoute()
const collapsed = ref(false)
const pwdVisible = ref(false)
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirm: '' })

const clockDate = ref('')
const clockTime = ref('')
let timer: any = null

const roleNames = computed(() => (store.roles || []).map((r: any) => r.name).join(' / '))

const avatarText = computed(() => {
  const name = store.userInfo.nickname || store.userInfo.username || 'U'
  return String(name).slice(0, 1).toUpperCase()
})

const kickerMap: Record<string, string> = {
  dashboard: 'Control Center',
  system: 'System Console',
  workflow: 'Workflow Engine',
  job: 'Scheduler',
  data: 'Data Pipeline',
  monitor: 'Observability'
}

const kicker = computed(() => {
  const seg = route.path.split('/')[1] || 'dashboard'
  return kickerMap[seg] || 'Workspace'
})

function tickClock() {
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  clockTime.value = `${pad(now.getHours())}:${pad(now.getMinutes())}`
  const weeks = ['日', '一', '二', '三', '四', '五', '六']
  clockDate.value = `${now.getMonth() + 1}月${now.getDate()}日 周${weeks[now.getDay()]}`
}

function handleCommand(command: string) {
  if (command === 'password') {
    pwdForm.oldPassword = ''
    pwdForm.newPassword = ''
    pwdForm.confirm = ''
    pwdVisible.value = true
  } else if (command === 'logout') {
    ElMessageBox.confirm('确认退出登录吗？', '提示', { type: 'warning' })
      .then(async () => {
        await store.logout()
        location.href = '/login'
      })
      .catch(() => {})
  }
}

async function changePassword() {
  if (!pwdForm.oldPassword || !pwdForm.newPassword) {
    ElMessage.warning('请填写完整密码')
    return
  }
  if (pwdForm.newPassword.length < 6) {
    ElMessage.warning('新密码至少 6 位')
    return
  }
  if (pwdForm.newPassword !== pwdForm.confirm) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  await service.put('/auth/password', {
    oldPassword: pwdForm.oldPassword,
    newPassword: pwdForm.newPassword
  })
  ElMessage.success('密码修改成功，请重新登录')
  pwdVisible.value = false
  await store.logout()
  location.href = '/login'
}

onMounted(() => {
  tickClock()
  timer = setInterval(tickClock, 30000)
})

onBeforeUnmount(() => {
  if (timer) clearInterval(timer)
})
</script>

<style scoped>
.shell {
  position: relative;
  z-index: 1;
  display: flex;
  height: 100vh;
  padding: 14px;
  gap: 14px;
}

.sidebar {
  width: 232px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  border-radius: 16px;
  border: 1px solid var(--app-line);
  background: #ffffff;
  box-shadow: var(--app-shadow);
  transition: width 0.25s ease;
  overflow: hidden;
}

.sidebar.collapsed {
  width: 78px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 20px 18px 16px;
}

.brand-mark {
  width: 38px;
  height: 38px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 11px;
  color: #ffffff;
  background: var(--app-gradient);
  box-shadow: 0 6px 14px rgba(79, 110, 247, 0.28);
}

.brand-text {
  min-width: 0;
}

.brand-name {
  font-size: 15px;
  font-weight: 700;
  color: var(--app-text);
  white-space: nowrap;
}

.brand-sub {
  margin-top: 3px;
  font-size: 9px;
  letter-spacing: 1.8px;
  color: #a3aec0;
}

.menu-scroll {
  flex: 1;
  padding: 4px 0;
}

.side-menu {
  border-right: none;
  background: transparent;
}

.side-menu :deep(.el-menu-item),
.side-menu :deep(.el-sub-menu__title) {
  height: 42px;
  line-height: 42px;
  margin: 3px 10px;
  border-radius: 9px;
  color: #5b6b85;
  font-size: 13.5px;
  transition: all 0.18s ease;
}

.side-menu :deep(.el-menu-item:hover),
.side-menu :deep(.el-sub-menu__title:hover) {
  background: #f5f8ff;
  color: var(--app-primary);
}

.side-menu :deep(.el-menu-item.is-active) {
  position: relative;
  color: var(--app-primary);
  background: #eef2ff;
  font-weight: 600;
}

.side-menu :deep(.el-menu-item.is-active::before) {
  content: '';
  position: absolute;
  left: 0;
  top: 32%;
  bottom: 32%;
  width: 3px;
  border-radius: 3px;
  background: var(--app-gradient);
}

.side-menu :deep(.el-sub-menu .el-menu-item) {
  height: 36px;
  line-height: 36px;
  margin: 2px 10px 2px 18px;
  font-size: 13px;
}

.sub-dot {
  width: 4px;
  height: 4px;
  margin-right: 9px;
  border-radius: 50%;
  background: currentColor;
  opacity: 0.35;
}

.side-menu :deep(.el-menu-item.is-active .sub-dot) {
  opacity: 0.9;
}

.sidebar-foot {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 14px 18px;
  border-top: 1px solid var(--app-line-soft);
  font-size: 12px;
  color: #9aa6b8;
}

.foot-text {
  flex: 1;
}

.foot-ver {
  font-size: 11px;
  color: #c1c9d6;
}

.online-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #22c55e;
  flex-shrink: 0;
}

.workspace {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  height: 100%;
}

.topbar {
  height: 60px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 18px;
  margin-bottom: 12px;
  border-radius: 14px;
  border: 1px solid var(--app-line);
  background: rgba(255, 255, 255, 0.86);
  backdrop-filter: blur(10px);
  -webkit-backdrop-filter: blur(10px);
  box-shadow: var(--app-shadow);
}

.topbar-left {
  display: flex;
  align-items: center;
  gap: 14px;
}

.icon-btn {
  width: 32px;
  height: 32px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 8px;
  border: 1px solid #eef1f7;
  background: #f8fafc;
  color: #7c8aa0;
  cursor: pointer;
  transition: all 0.18s;
}

.icon-btn:hover {
  color: var(--app-primary);
  border-color: #d5ddf9;
  background: #f2f5ff;
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: 14px;
}

.clock {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  line-height: 1.3;
}

.clock-time {
  font-size: 14px;
  font-weight: 600;
  color: #42526b;
}

.clock-date {
  font-size: 10.5px;
  color: #a3aec0;
}

.divider-line {
  width: 1px;
  height: 20px;
  background: #eef1f7;
}

.role-pill {
  max-width: 200px;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  padding: 4px 11px;
  border-radius: 999px;
  font-size: 11px;
  color: var(--app-primary);
  border: 1px solid #dbe3fe;
  background: #eef2ff;
}

.user-chip {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 10px 4px 4px;
  border-radius: 999px;
  border: 1px solid #eef1f7;
  background: #ffffff;
  cursor: pointer;
  transition: all 0.18s;
  outline: none;
}

.user-chip:hover {
  border-color: #d5ddf9;
  background: #f8faff;
}

.avatar {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  font-weight: 600;
  color: #ffffff;
  background: var(--app-gradient);
}

.user-name {
  font-size: 13px;
  color: #42526b;
}

.content {
  flex: 1;
  overflow-y: auto;
  overflow-x: hidden;
  padding: 2px 4px 8px;
}

.page-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  padding: 4px 6px 0;
  margin-bottom: 14px;
}

.page-kicker {
  font-size: 10.5px;
  letter-spacing: 1.6px;
  text-transform: uppercase;
  color: #a3aec0;
}

.page-title-lg {
  margin: 6px 0 0;
  font-size: 23px;
  font-weight: 700;
  letter-spacing: 0.4px;
  color: var(--app-text);
}

.page-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-bottom: 3px;
}

.status-pill {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 4px 11px;
  border-radius: 999px;
  font-size: 11px;
  color: #15803d;
  border: 1px solid #cdeed9;
  background: #eefaf2;
}

.page-path {
  font-size: 11.5px;
  color: #c1c9d6;
}

@media (max-width: 1100px) {
  .clock,
  .role-pill {
    display: none;
  }
}

@media (max-width: 820px) {
  .shell {
    padding: 8px;
    gap: 8px;
  }

  .sidebar {
    width: 78px;
  }

  .page-heading {
    display: none;
  }
}
</style>