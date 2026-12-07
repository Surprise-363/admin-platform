<template>
  <div class="dash">
    <section class="hero">
      <div class="hero-main">
        <div class="hero-kicker">欢迎回来</div>
        <h1>{{ greeting }}，{{ displayName }}</h1>
        <p class="hero-sub">{{ todayText }} · 今天也保持专注，一切井然有序。</p>
        <div class="hero-chips">
          <span class="chip"><span class="chip-dot"></span>服务运行正常</span>
          <span class="chip">待办 {{ data.pendingTaskCount ?? 0 }} 项</span>
          <router-link to="/workflow/todo" class="chip chip-link">
            处理待办
            <el-icon :size="12"><Right /></el-icon>
          </router-link>
        </div>
      </div>
      <div class="hero-visual">
        <span class="ring ring-a"></span>
        <span class="ring ring-b"></span>
        <span class="core"><el-icon :size="26"><Cpu /></el-icon></span>
      </div>
    </section>

    <div class="stat-grid">
      <div
        v-for="card in cards"
        :key="card.key"
        class="stat-card"
        :style="{ '--accent': card.accent, '--soft': card.soft }"
      >
        <div class="stat-top">
          <span class="stat-icon">
            <el-icon :size="18"><component :is="card.icon" /></el-icon>
          </span>
          <span class="stat-tag">{{ card.tag }}</span>
        </div>
        <div class="stat-value">{{ display[card.key] ?? 0 }}</div>
        <div class="stat-label">{{ card.label }}</div>
      </div>
    </div>

    <div class="dash-grid">
      <section class="panel chart-panel">
        <header class="panel-head">
          <div>
            <div class="panel-kicker">登录趋势</div>
            <h3>近 7 天活跃情况</h3>
          </div>
          <span class="panel-tag">今日 {{ data.todayLogins ?? 0 }} 次</span>
        </header>
        <div ref="chartRef" class="chart"></div>
      </section>

      <section class="panel feed-panel">
        <header class="panel-head">
          <div>
            <div class="panel-kicker">通知中心</div>
            <h3>系统公告</h3>
          </div>
          <router-link v-if="store.hasPerm('system:notice:list')" to="/system/notice" class="more-link">
            查看全部
          </router-link>
        </header>
        <el-empty v-if="!data.notices?.length" description="暂无公告" :image-size="60" />
        <div v-for="notice in data.notices || []" :key="notice.id" class="feed-item">
          <span class="feed-dot" :class="{ warning: notice.type === 2 }"></span>
          <div class="feed-body">
            <div class="feed-title">{{ notice.title }}</div>
            <div class="feed-time">{{ notice.createTime }}</div>
          </div>
          <span class="feed-tag">{{ notice.type === 2 ? '公告' : '通知' }}</span>
        </div>

        <div class="quick-head">快捷入口</div>
        <div class="quick-grid">
          <router-link v-if="store.hasPerm('wf:todo')" to="/workflow/todo" class="quick-item">
            <el-icon :size="15"><Clock /></el-icon>
            <span>待办审批</span>
          </router-link>
          <router-link v-if="store.hasPerm('wf:definition:list')" to="/workflow/definition" class="quick-item">
            <el-icon :size="15"><Share /></el-icon>
            <span>流程设计</span>
          </router-link>
          <router-link v-if="store.hasPerm('job:list')" to="/job/list" class="quick-item">
            <el-icon :size="15"><AlarmClock /></el-icon>
            <span>调度任务</span>
          </router-link>
          <router-link v-if="store.hasPerm('data:task:list')" to="/data/task" class="quick-item">
            <el-icon :size="15"><UploadFilled /></el-icon>
            <span>数据任务</span>
          </router-link>
        </div>
      </section>
    </div>

    <div class="dash-grid">
      <section class="panel">
        <header class="panel-head">
          <div>
            <div class="panel-kicker">操作记录</div>
            <h3>最近操作</h3>
          </div>
        </header>
        <el-table :data="data.recentOperLogs || []" size="small" empty-text="暂无数据">
          <el-table-column prop="operName" label="操作人" width="100" />
          <el-table-column prop="module" label="模块" width="110" />
          <el-table-column prop="operType" label="动作" width="90" />
          <el-table-column prop="duration" label="耗时" width="80">
            <template #default="{ row }">
              <span class="mono duration">{{ row.duration }}ms</span>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="时间" min-width="150" />
        </el-table>
      </section>

      <section class="panel">
        <header class="panel-head">
          <div>
            <div class="panel-kicker">访问记录</div>
            <h3>最近登录</h3>
          </div>
        </header>
        <el-table :data="data.recentLoginLogs || []" size="small" empty-text="暂无数据">
          <el-table-column prop="username" label="用户" width="100" />
          <el-table-column prop="ip" label="IP" width="120" />
          <el-table-column prop="browser" label="浏览器" width="90" />
          <el-table-column label="结果" width="80">
            <template #default="{ row }">
              <span class="login-state" :class="{ fail: row.status !== 1 }">
                {{ row.status === 1 ? '成功' : '失败' }}
              </span>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="时间" min-width="150" />
        </el-table>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import * as echarts from 'echarts'
import service from '@/api/request'
import { useUserStore } from '@/stores/user'

const store = useUserStore()
const data = reactive<any>({})
const display = reactive<Record<string, number>>({})
const chartRef = ref<HTMLElement>()
let chart: echarts.ECharts | null = null

const cards = [
  { key: 'userCount', label: '用户总数', tag: 'USERS', icon: 'User', accent: '#4f6ef7', soft: '#eef2ff' },
  { key: 'onlineCount', label: '在线用户', tag: 'ONLINE', icon: 'Connection', accent: '#16a34a', soft: '#eefaf2' },
  { key: 'pendingTaskCount', label: '待办任务', tag: 'TODO', icon: 'Clock', accent: '#d97706', soft: '#fff6e8' },
  { key: 'runningInstanceCount', label: '运行中流程', tag: 'FLOW', icon: 'Share', accent: '#7c6cf8', soft: '#f3f0ff' },
  { key: 'todayJobRuns', label: '今日调度', tag: 'JOBS', icon: 'AlarmClock', accent: '#0891b2', soft: '#e8f7fd' },
  { key: 'todayJobFails', label: '调度失败', tag: 'ALERT', icon: 'WarningFilled', accent: '#e0567a', soft: '#fdeef2' }
]

const displayName = computed(() => store.userInfo.nickname || store.userInfo.username || '管理员')

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '凌晨好'
  if (hour < 12) return '上午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

const todayText = computed(() =>
  new Intl.DateTimeFormat('zh-CN', { month: 'long', day: 'numeric', weekday: 'long' }).format(new Date())
)

function animateValue(key: string, target: number) {
  const start = display[key] ?? 0
  const diff = target - start
  const t0 = performance.now()
  const step = (t: number) => {
    const p = Math.min(1, (t - t0) / 700)
    const eased = 1 - Math.pow(1 - p, 3)
    display[key] = Math.round(start + diff * eased)
    if (p < 1) requestAnimationFrame(step)
  }
  requestAnimationFrame(step)
}

async function load() {
  const res: any = await service.get('/monitor/dashboard')
  Object.assign(data, res.data)
  for (const card of cards) {
    animateValue(card.key, Number(data[card.key] || 0))
  }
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
    tooltip: {
      trigger: 'axis',
      backgroundColor: '#ffffff',
      borderColor: '#edf1f8',
      textStyle: { color: '#42526b' },
      extraCssText: 'box-shadow: 0 8px 24px rgba(31,42,68,.12); border-radius: 10px;'
    },
    grid: { left: 40, right: 20, top: 26, bottom: 28 },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: trend.map((t: any) => t.date),
      axisLine: { lineStyle: { color: '#e9eef6' } },
      axisTick: { show: false },
      axisLabel: { color: '#9aa6b8', fontSize: 11 }
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      axisLabel: { color: '#9aa6b8', fontSize: 11 },
      splitLine: { lineStyle: { color: '#f1f4f9' } }
    },
    series: [
      {
        name: '登录次数',
        type: 'line',
        smooth: true,
        symbol: 'circle',
        symbolSize: 6,
        data: trend.map((t: any) => t.count),
        lineStyle: {
          width: 2.4,
          color: new echarts.graphic.LinearGradient(0, 0, 1, 0, [
            { offset: 0, color: '#4f6ef7' },
            { offset: 1, color: '#7c6cf8' }
          ])
        },
        itemStyle: {
          color: '#4f6ef7',
          borderColor: '#ffffff',
          borderWidth: 2
        },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(79,110,247,.18)' },
            { offset: 1, color: 'rgba(79,110,247,0)' }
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
.dash {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.hero {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 160px;
  padding: 28px 32px;
  border-radius: 18px;
  border: 1px solid #e9edf9;
  background: linear-gradient(120deg, #eef3ff 0%, #f6f1ff 55%, #eefaff 100%);
  box-shadow: 0 8px 24px rgba(79, 110, 247, 0.06);
  overflow: hidden;
}

.hero-main {
  position: relative;
  z-index: 1;
}

.hero-kicker {
  font-size: 11px;
  letter-spacing: 1.4px;
  color: #8d9ab0;
}

.hero h1 {
  margin: 8px 0 8px;
  font-size: 28px;
  font-weight: 700;
  letter-spacing: 0.4px;
  color: var(--app-text);
}

.hero-sub {
  margin: 0;
  font-size: 12.5px;
  color: #7c8aa0;
}

.hero-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 9px;
  margin-top: 18px;
}

.chip {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 6px 12px;
  border-radius: 999px;
  font-size: 11.5px;
  color: #5b6b85;
  border: 1px solid rgba(255, 255, 255, 0.9);
  background: rgba(255, 255, 255, 0.75);
}

.chip-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #22c55e;
}

.chip-link {
  color: var(--app-primary);
  text-decoration: none;
  border-color: #dbe3fe;
  background: #ffffff;
  transition: all 0.18s;
}

.chip-link:hover {
  box-shadow: 0 4px 12px rgba(79, 110, 247, 0.15);
}

.hero-visual {
  position: relative;
  width: 210px;
  height: 128px;
  flex-shrink: 0;
}

.ring {
  position: absolute;
  top: 50%;
  left: 50%;
  border-radius: 50%;
  transform: translate(-50%, -50%);
  border: 1px solid rgba(79, 110, 247, 0.14);
}

.ring-a {
  width: 130px;
  height: 130px;
}

.ring-b {
  width: 186px;
  height: 186px;
  border-color: rgba(124, 108, 248, 0.1);
}

.core {
  position: absolute;
  top: 50%;
  left: 50%;
  width: 58px;
  height: 58px;
  transform: translate(-50%, -50%);
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  color: #ffffff;
  background: var(--app-gradient);
  box-shadow: 0 10px 24px rgba(79, 110, 247, 0.25);
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 12px;
}

.stat-card {
  padding: 16px;
  border-radius: 14px;
  border: 1px solid var(--app-line);
  background: #ffffff;
  box-shadow: var(--app-shadow);
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}

.stat-card:hover {
  transform: translateY(-2px);
  box-shadow: var(--app-shadow-hover);
}

.stat-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.stat-icon {
  width: 34px;
  height: 34px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 10px;
  color: var(--accent);
  background: var(--soft);
}

.stat-tag {
  font-size: 9px;
  letter-spacing: 1.2px;
  color: #b3bdcc;
}

.stat-value {
  margin-top: 12px;
  font-size: 27px;
  font-weight: 700;
  line-height: 1.1;
  color: var(--app-text);
}

.stat-label {
  margin-top: 6px;
  font-size: 12px;
  color: #8d9ab0;
}

.dash-grid {
  display: grid;
  grid-template-columns: 1.55fr 1fr;
  gap: 14px;
}

.panel {
  padding: 18px 20px;
  border-radius: 16px;
  border: 1px solid var(--app-line);
  background: #ffffff;
  box-shadow: var(--app-shadow);
  min-width: 0;
}

.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 12px;
}

.panel-kicker {
  font-size: 10.5px;
  letter-spacing: 1.2px;
  color: #a3aec0;
}

.panel-head h3 {
  margin: 5px 0 0;
  font-size: 16px;
  font-weight: 600;
  color: var(--app-text);
}

.panel-tag {
  padding: 4px 10px;
  border-radius: 999px;
  font-size: 10.5px;
  color: #6d7f9c;
  border: 1px solid #eef1f7;
  background: #f8fafc;
}

.more-link {
  font-size: 11.5px;
  color: var(--app-primary);
  text-decoration: none;
}

.more-link:hover {
  text-decoration: underline;
}

.chart {
  height: 252px;
}

.feed-item {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 10px 2px;
  border-bottom: 1px solid #f4f6fa;
}

.feed-item:last-of-type {
  border-bottom: none;
}

.feed-dot {
  width: 6px;
  height: 6px;
  flex-shrink: 0;
  border-radius: 50%;
  background: var(--app-primary);
}

.feed-dot.warning {
  background: #f59e0b;
}

.feed-body {
  flex: 1;
  min-width: 0;
}

.feed-title {
  font-size: 13px;
  color: #42526b;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.feed-time {
  margin-top: 3px;
  font-size: 11px;
  color: #a3aec0;
}

.feed-tag {
  font-size: 10px;
  padding: 2px 8px;
  border-radius: 6px;
  color: #6d7f9c;
  border: 1px solid #eef1f7;
  background: #f8fafc;
}

.quick-head {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid #f4f6fa;
  font-size: 10.5px;
  letter-spacing: 1.2px;
  color: #a3aec0;
}

.quick-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
  margin-top: 10px;
}

.quick-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 9px;
  border: 1px solid #eef1f7;
  background: #fbfcfe;
  color: #5b6b85;
  font-size: 12.5px;
  text-decoration: none;
  transition: all 0.18s;
}

.quick-item:hover {
  color: var(--app-primary);
  border-color: #d5ddf9;
  background: #f5f8ff;
}

.duration {
  color: #5b6b85;
  font-size: 12px;
}

.login-state {
  color: #15803d;
  font-size: 12px;
}

.login-state.fail {
  color: #d63c5e;
}

@media (max-width: 1320px) {
  .stat-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 1200px) {
  .dash-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 900px) {
  .hero-visual {
    display: none;
  }

  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>