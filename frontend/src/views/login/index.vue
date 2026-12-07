<template>
  <div class="auth-page">
    <div class="blob blob-a"></div>
    <div class="blob blob-b"></div>

    <div class="auth-card">
      <div class="auth-mark">
        <el-icon :size="22"><Platform /></el-icon>
      </div>
      <h1 class="auth-title">通用后台管理系统</h1>
      <p class="auth-sub">ADMIN PLATFORM · 简洁高效的管理工作台</p>

      <el-form ref="formRef" :model="form" :rules="rules" size="large" class="auth-form" @keyup.enter="submit">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="用户名" :prefix-icon="User" clearable />
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="form.password" placeholder="密码" :prefix-icon="Lock" type="password" show-password />
        </el-form-item>
        <el-form-item prop="captcha">
          <div class="captcha-row">
            <el-input v-model="form.captcha" placeholder="验证码" :prefix-icon="Key" />
            <img v-if="captchaImg" :src="captchaImg" class="captcha-img" title="点击刷新" @click="loadCaptcha" />
            <div v-else class="captcha-img placeholder" @click="loadCaptcha">点击获取</div>
          </div>
        </el-form-item>
        <el-button type="primary" class="submit-btn" :loading="loading" @click="submit">登 录</el-button>
      </el-form>

      <div class="auth-hint">
        <div class="hint-line">
          <span class="hint-key">管理员</span>
          <span class="hint-text">admin / admin123</span>
        </div>
        <div class="hint-line">
          <span class="hint-key">审批人</span>
          <span class="hint-text">zhangsan（经理）· lisi（人事）· wangwu（发起）</span>
        </div>
      </div>
    </div>

    <div class="auth-footer">Spring Boot 3 · Vue 3 · 工作流引擎 · 任务调度</div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Key, Lock, User } from '@element-plus/icons-vue'
import service from '@/api/request'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const store = useUserStore()
const formRef = ref()
const loading = ref(false)
const captchaImg = ref('')
const form = reactive({ username: 'admin', password: 'admin123', uuid: '', captcha: '' })
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function loadCaptcha() {
  const res: any = await service.get('/auth/captcha')
  form.uuid = res.data.uuid
  captchaImg.value = res.data.img
  form.captcha = ''
}

async function submit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    await store.login({ ...form })
    ElMessage.success('登录成功')
    router.push('/')
  } catch {
    loadCaptcha()
  } finally {
    loading.value = false
  }
}

onMounted(loadCaptcha)
</script>

<style scoped>
.auth-page {
  position: relative;
  z-index: 1;
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 24px;
  overflow: hidden;
  background:
    radial-gradient(760px 520px at 88% -10%, rgba(124, 108, 248, 0.14), transparent 62%),
    radial-gradient(700px 520px at -6% 100%, rgba(79, 110, 247, 0.12), transparent 60%),
    #f4f6fb;
}

.blob {
  position: absolute;
  border-radius: 50%;
  filter: blur(70px);
  pointer-events: none;
}

.blob-a {
  width: 420px;
  height: 420px;
  top: -160px;
  right: -100px;
  background: rgba(167, 185, 255, 0.35);
}

.blob-b {
  width: 380px;
  height: 380px;
  bottom: -170px;
  left: -90px;
  background: rgba(196, 181, 253, 0.3);
}

.auth-card {
  position: relative;
  width: 424px;
  max-width: 92vw;
  padding: 38px 38px 30px;
  border-radius: 20px;
  background: #ffffff;
  border: 1px solid #edf1f8;
  box-shadow: 0 24px 60px rgba(31, 42, 68, 0.12), 0 2px 6px rgba(31, 42, 68, 0.04);
  animation: rise 0.45s ease both;
}

@keyframes rise {
  from {
    opacity: 0;
    transform: translateY(14px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.auth-mark {
  width: 46px;
  height: 46px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 13px;
  color: #ffffff;
  background: var(--app-gradient);
  box-shadow: 0 8px 18px rgba(79, 110, 247, 0.28);
}

.auth-title {
  margin: 20px 0 6px;
  font-size: 24px;
  font-weight: 700;
  color: var(--app-text);
  letter-spacing: 0.5px;
}

.auth-sub {
  margin: 0;
  font-size: 12px;
  letter-spacing: 0.8px;
  color: #9aa6b8;
}

.auth-form {
  margin-top: 26px;
}

.auth-form :deep(.el-input__wrapper) {
  height: 44px;
  border-radius: 10px;
}

.captcha-row {
  display: flex;
  gap: 10px;
  width: 100%;
}

.captcha-img {
  width: 128px;
  height: 44px;
  flex-shrink: 0;
  border-radius: 10px;
  border: 1px solid #e5eaf3;
  cursor: pointer;
  object-fit: cover;
  background: #eef2f8;
}

.captcha-img.placeholder {
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  color: #9aa6b8;
  background: #f7f9fc;
}

.submit-btn {
  width: 100%;
  height: 44px;
  margin-top: 6px;
  border-radius: 10px;
  font-size: 14.5px;
  font-weight: 600;
  letter-spacing: 6px;
}

.auth-hint {
  margin-top: 24px;
  padding-top: 16px;
  border-top: 1px solid #f0f3f9;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.hint-line {
  display: flex;
  align-items: center;
  gap: 9px;
}

.hint-key {
  padding: 2px 8px;
  border-radius: 6px;
  font-size: 10.5px;
  color: #6d7f9c;
  background: #f3f6fb;
}

.hint-text {
  font-size: 12px;
  color: #9aa6b8;
}

.auth-footer {
  position: absolute;
  bottom: 22px;
  font-size: 11px;
  letter-spacing: 1px;
  color: #b3bdcc;
}
</style>