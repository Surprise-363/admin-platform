<template>
  <div v-loading="loading">
    <el-row :gutter="14">
      <el-col :xs="24" :md="12">
        <el-card shadow="never" class="panel">
          <template #header><span>运行环境</span></template>
          <el-descriptions :column="1" border size="small">
            <el-descriptions-item label="操作系统">{{ data.osName }} {{ data.osArch }}</el-descriptions-item>
            <el-descriptions-item label="Java 版本">{{ data.javaVersion }}</el-descriptions-item>
            <el-descriptions-item label="Java 路径">{{ data.javaHome }}</el-descriptions-item>
            <el-descriptions-item label="处理器核数">{{ data.processors }}</el-descriptions-item>
            <el-descriptions-item label="线程数">{{ data.threadCount }}</el-descriptions-item>
            <el-descriptions-item label="启动时间">{{ data.startTime }}</el-descriptions-item>
            <el-descriptions-item label="运行时长">{{ formatUptime(data.uptimeMillis) }}</el-descriptions-item>
            <el-descriptions-item label="服务器时间">{{ data.serverTime }}</el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>
      <el-col :xs="24" :md="12">
        <el-card shadow="never" class="panel">
          <template #header><span>资源使用</span></template>
          <div class="metric">
            <div class="metric-head">
              <span>JVM 堆内存</span>
              <span>{{ formatBytes(data.heap?.used) }} / {{ formatBytes(data.heap?.max) }}</span>
            </div>
            <el-progress :percentage="data.heap?.percent || 0" :color="percentColor(data.heap?.percent)" />
          </div>
          <div class="metric">
            <div class="metric-head">
              <span>磁盘（{{ data.disk?.path }}）</span>
              <span>已用 {{ data.disk?.percent || 0 }}%</span>
            </div>
            <el-progress :percentage="data.disk?.percent || 0" :color="percentColor(data.disk?.percent)" />
          </div>
          <div class="metric-grid">
            <div class="metric-box">
              <div class="box-label">CPU 负载</div>
              <div class="box-value">{{ data.cpuLoad != null ? data.cpuLoad + '%' : '-' }}</div>
            </div>
            <div class="metric-box">
              <div class="box-label">物理内存</div>
              <div class="box-value">{{ formatBytes(data.physicalFree) }} 可用</div>
            </div>
            <div class="metric-box">
              <div class="box-label">数据库</div>
              <div class="box-value">
                <el-tag :type="data.database === 'UP' ? 'success' : 'danger'">{{ data.database }}</el-tag>
              </div>
            </div>
            <div class="metric-box">
              <div class="box-label">JVM 空闲</div>
              <div class="box-value">{{ formatBytes(data.jvmMemory?.free) }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never" class="panel mt14">
      <template #header>
        <div class="head-row">
          <span>健康检查</span>
          <el-button size="small" icon="Refresh" @click="load">刷新</el-button>
        </div>
      </template>
      <div class="health">
        <el-tag :type="health === 'UP' ? 'success' : health ? 'danger' : 'info'" size="large">
          {{ health === 'UP' ? '服务运行正常' : health ? '服务异常' : '检测中...' }}
        </el-tag>
        <span class="muted">数据来源：数据库连通探测与 JVM/磁盘运行时指标</span>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import service from '@/api/request'

const loading = ref(false)
const data = reactive<any>({})
const health = ref('')

function formatBytes(bytes: number | undefined) {
  if (bytes === undefined || bytes === null) return '-'
  const units = ['B', 'KB', 'MB', 'GB', 'TB']
  let value = bytes
  let index = 0
  while (value >= 1024 && index < units.length - 1) {
    value /= 1024
    index++
  }
  return value.toFixed(index === 0 ? 0 : 1) + ' ' + units[index]
}

function formatUptime(ms: number | undefined) {
  if (!ms) return '-'
  const seconds = Math.floor(ms / 1000)
  const days = Math.floor(seconds / 86400)
  const hours = Math.floor((seconds % 86400) / 3600)
  const minutes = Math.floor((seconds % 3600) / 60)
  return `${days} 天 ${hours} 小时 ${minutes} 分钟`
}

function percentColor(percent: number) {
  if (percent >= 85) return '#f56c6c'
  if (percent >= 65) return '#e6a23c'
  return '#67c23a'
}

async function load() {
  loading.value = true
  try {
    const res: any = await service.get('/monitor/server')
    Object.assign(data, res.data)
    try {
      const h: any = await service.get('/monitor/health')
      health.value = h?.data?.status || ''
    } catch {
      health.value = 'DOWN'
    }
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.metric {
  margin-bottom: 16px;
}

.metric-head {
  display: flex;
  justify-content: space-between;
  color: #606266;
  font-size: 13px;
  margin-bottom: 6px;
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10px;
  margin-top: 6px;
}

.metric-box {
  background: #f8fafc;
  border: 1px solid #eef1f7;
  border-radius: 10px;
  padding: 12px;
  text-align: center;
}

.box-label {
  color: #8d9ab0;
  font-size: 12px;
  margin-bottom: 6px;
}

.box-value {
  color: #1f2a44;
  font-weight: 600;
  font-size: 14px;
}

.head-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.health {
  display: flex;
  align-items: center;
  gap: 14px;
}

.muted {
  color: #909399;
  font-size: 12.5px;
}

.mt14 {
  margin-top: 14px;
}
</style>