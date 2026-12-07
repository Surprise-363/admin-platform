<template>
  <div>
    <el-row :gutter="14">
      <el-col v-for="card in cards" :key="card.key" :xs="12" :sm="8" :md="4">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-icon" :style="{ background: card.bg, color: card.color }">
            <el-icon :size="22"><component :is="card.icon" /></el-icon>
          </div>
          <div class="stat-body">
            <div class="stat-value">{{ data[card.key] ?? 0 }}</div>
            <div class="stat-label">{{ card.label }}</div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="14" class="mt14">
      <el-col :xs="24" :md="16">
        <el-card shadow="never" class="panel">
          <template #header>
            <div class="panel-head">
              <span>近 7 天登录趋势</span>
              <el-tag size="small" type="info">今日登录 {{ data.todayLogins ?? 0 }} 次</el-tag>
            </div>
          </template>
          <div ref="chartRef" class="chart"></div>
        </el-card>
      </el-col>
      <el-col :xs="24" :md="8">
        <el-card shadow="never" class="panel">
          <template #header>
            <div class="panel-head">
              <span>系统公告</span>
              <router-link v-if="store.hasPerm('system:notice:list')" to="/system/notice" class="link">更多</router-link>
            </div>
          </template>
          <el-empty v-if="!data.notices?.length" description="暂无公告" :image-size="70" />
          <div v-for="notice in data.notices || []" :key="notice.id" class="notice-item">
            <el-tag size="small" :type="notice.type === 2 ? 'warning' : 'primary'">
              {{ notice.type === 2 ? '公告' : '通知' }}
            </el-tag>
            <div class="notice-content">
              <div class="notice-title">{{ notice.title }}</div>
              <div class="notice-time">{{ notice.createTime }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="14" class="mt14">
      <el-col :xs="24" :md="12">
        <el-card shadow="never" class="panel">
          <template #header><span>最近操作</span></template>
          <el-table :data="data.recentOperLogs || []" size="small" empty-text="暂无数据">
            <el-table-column prop="operName" label="操作人" width="100" />
            <el-table-column prop="module" label="模块" width="110" />
            <el-table-column prop="operType" label="动作" width="90" />
            <el-table-column prop="duration" label="耗时" width="80">
              <template #default="{ row }">{{ row.duration }}ms</template>
            </el-table-column>
            <el-table-column prop="createTime" label="时间" min-width="150" />
          </el-table>
        </el-card>
      </el-col>
      <el-col :xs="24" :md="12">
        <el-card shadow="never" class="panel">
          <template #header><span>最近登录</span></template>
          <el-table :data="data.recentLoginLogs || []" size="small" empty-text="暂无数据">
            <el-table-column prop="username" label="用户" width="100" />
            <el-table-column prop="ip" label="IP" width="120" />
            <el-table-column prop="browser" label="浏览器" width="90" />
            <el-table-column label="结果" width="80">
              <template #default="{ row }">
                <el-tag size="small" :type="row.status === 1 ? 'success' : 'danger'">
                  {{ row.status === 1 ? '成功' : '失败' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="createTime" label="时间" min-width="150" />
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import * as echarts from 'echarts'
import service from '@/api/request'
import { useUserStore } from '@/stores/user'

const store = useUserStore()
const data = reactive<any>({})
const chartRef = ref<HTMLElement>()
let chart: echarts.ECharts | null = null

const cards = [
  { key: 'userCount', label: '用户总数', icon: 'User', color: '#409eff', bg: '#ecf5ff' },
  { key: 'onlineCount', label: '在线用户', icon: 'Connection', color: '#67c23a', bg: '#f0f9eb' },
  { key: 'pendingTaskCount', label: '待办任务', icon: 'Clock', color: '#e6a23c', bg: '#fdf6ec' },
  { key: 'runningInstanceCount', label: '运行中流程', icon: 'Share', color: '#909399', bg: '#f4f4f5' },
  { key: 'todayJobRuns', label: '今日调度', icon: 'AlarmClock', color: '#409eff', bg: '#ecf5ff' },
  { key: 'todayJobFails', label: '今日调度失败', icon: 'WarningFilled', color: '#f56c6c', bg: '#fef0f0' }
]

async function load() {
  const res: any = await service.get('/monitor/dashboard')
  Object.assign(data, res.data)
  await nextTick()
  renderChart()
}

function renderChart() {
  if (!chartRef.value) return
  if (!chart) {
    chart = echarts.init(chartRef.value)
  }
  const trend = data.loginTrend || []
  chart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 40, right: 20, top: 30, bottom: 30 },
    xAxis: { type: 'category', data: trend.map((t: any) => t.date), axisLine: { lineStyle: { color: '#dcdfe6' } } },
    yAxis: { type: 'value', minInterval: 1, splitLine: { lineStyle: { color: '#f0f0f0' } } },
    series: [
      {
        name: '登录次数',
        type: 'bar',
        barWidth: 26,
        data: trend.map((t: any) => t.count),
        itemStyle: {
          borderRadius: [6, 6, 0, 0],
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: '#409eff' },
            { offset: 1, color: '#79bbff' }
          ])
        }
      }
    ]
  })
}

function onResize() {
  chart?.resize()
}

onMounted(() => {
  load()
  window.addEventListener('resize', onResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  chart?.dispose()
  chart = null
})
</script>

<style scoped>
.stat-card :deep(.el-card__body) {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px;
}

.stat-icon {
  width: 46px;
  height: 46px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.stat-value {
  font-size: 22px;
  font-weight: 700;
  line-height: 1.1;
}

.stat-label {
  font-size: 12.5px;
  color: #909399;
  margin-top: 4px;
}

.mt14 {
  margin-top: 14px;
}

.panel {
  margin-bottom: 14px;
}

.panel-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.chart {
  height: 280px;
}

.link {
  color: #409eff;
  text-decoration: none;
  font-size: 13px;
}

.notice-item {
  display: flex;
  gap: 10px;
  padding: 9px 0;
  border-bottom: 1px dashed #f0f0f0;
}

.notice-item:last-child {
  border-bottom: none;
}

.notice-content {
  min-width: 0;
}

.notice-title {
  font-size: 13.5px;
  margin-bottom: 4px;
}

.notice-time {
  font-size: 12px;
  color: #b1b3b8;
}
</style>