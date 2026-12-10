<template>
  <div class="dashboard-wrap">
    <!-- 顶部清新留白欢迎卡片 -->
    <section class="welcome-banner">
      <div class="welcome-left">
        <div class="greeting-box">
          <span>{{ greetingTip }}，</span>
          <span class="username-text">{{ userStore.realName || userStore.username || '用户' }}</span>
        </div>
        <div class="welcome-sub">压力仪表全链路仓储与智能知识库平台</div>
        <div class="welcome-pills">
          <span class="pill">账号：<strong>{{ userStore.username || '-' }}</strong></span>
          <span class="pill">角色：<strong>{{ roleText }}</strong></span>
          <span class="pill">登录时间：<strong>{{ pageOpenTime }}</strong></span>
          <span class="pill pill-status">
            <span class="live-dot"></span>
            本地仓区 · 运行正常 22°C
          </span>
        </div>
      </div>

      <div class="welcome-art" aria-hidden="true">
        <svg width="136" height="92" viewBox="0 0 136 92" fill="none">
          <defs>
            <linearGradient id="wms-gauge-ring" x1="28" y1="10" x2="108" y2="86" gradientUnits="userSpaceOnUse">
              <stop offset="0%" stop-color="#7dd3fc" />
              <stop offset="50%" stop-color="#c4b5fd" />
              <stop offset="100%" stop-color="#6ee7b7" />
            </linearGradient>
          </defs>
          <circle cx="24" cy="28" r="3" fill="#c4b5fd" opacity="0.6" />
          <circle cx="116" cy="24" r="4" fill="#7dd3fc" opacity="0.55" />
          <circle cx="122" cy="62" r="2.5" fill="#fdba74" opacity="0.65" />
          <circle cx="16" cy="68" r="2.5" fill="#6ee7b7" opacity="0.65" />
          <circle cx="68" cy="46" r="34" stroke="url(#wms-gauge-ring)" stroke-width="2" fill="#ffffff" />
          <circle cx="68" cy="46" r="27" stroke="#e5e9f0" stroke-width="1.2" stroke-dasharray="3 4" />
          <path d="M68 46L84 32" stroke="#1f2328" stroke-width="2" stroke-linecap="round" />
          <circle cx="68" cy="46" r="4" fill="#ffffff" stroke="#1f2328" stroke-width="1.8" />
          <path d="M44 84H92" stroke="#e5e9f0" stroke-width="1.5" stroke-linecap="round" />
        </svg>
      </div>
    </section>

    <!-- 4 张轻量化 KPI 统计卡片 -->
    <el-row :gutter="16" class="summary-row">
      <el-col :xs="12" :sm="6">
        <div class="stat-card">
          <div class="stat-top">
            <span class="stat-label">采购订单</span>
            <span class="stat-pill pill-mint">订单</span>
          </div>
          <div class="stat-number">{{ stats.totalOrders }}</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat-card">
          <div class="stat-top">
            <span class="stat-label">入库单</span>
            <span class="stat-pill pill-sky">入库</span>
          </div>
          <div class="stat-number">{{ stats.totalInbounds }}</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat-card">
          <div class="stat-top">
            <span class="stat-label">出库单</span>
            <span class="stat-pill pill-lavender">出库</span>
          </div>
          <div class="stat-number">{{ stats.totalOutbounds }}</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat-card">
          <div class="stat-top">
            <span class="stat-label">物料种类</span>
            <span class="stat-pill pill-peach">物料</span>
          </div>
          <div class="stat-number">{{ stats.totalMaterials }}</div>
        </div>
      </el-col>
    </el-row>

    <!-- 中间行：快捷入口 + 待办事项并排 -->
    <el-row :gutter="16">
      <el-col :xs="24" :lg="13">
        <el-card shadow="never" class="mid-card">
          <template #header><span>快捷入口</span></template>
          <div class="quick-grid">
            <button
              v-permission="'purchase:inbound:create'"
              type="button"
              class="quick-tile"
              @click="router.push('/purchase/inbound')"
            >
              <el-icon class="quick-icon"><Download /></el-icon>
              <span>入库管理</span>
            </button>
            <button
              v-permission="'outbound:manage:create'"
              type="button"
              class="quick-tile"
              @click="router.push('/outbound/outbound')"
            >
              <el-icon class="quick-icon"><Upload /></el-icon>
              <span>出库管理</span>
            </button>
            <button
              v-permission="'inventory:pick:list'"
              type="button"
              class="quick-tile"
              @click="router.push('/inventory/pick-application')"
            >
              <el-icon class="quick-icon"><EditPen /></el-icon>
              <span>领料申请</span>
            </button>
            <button
              v-permission="'purchase:order:list'"
              type="button"
              class="quick-tile"
              @click="router.push('/purchase/purchase-order')"
            >
              <el-icon class="quick-icon"><Tickets /></el-icon>
              <span>采购订单</span>
            </button>
            <button type="button" class="quick-tile" @click="router.push('/inventory/stock-query')">
              <el-icon class="quick-icon"><Search /></el-icon>
              <span>库存查询</span>
            </button>
            <button type="button" class="quick-tile" @click="router.push('/rag/chat')">
              <el-icon class="quick-icon"><ChatDotRound /></el-icon>
              <span>智能问答</span>
            </button>
          </div>
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="11">
        <el-card shadow="never" class="mid-card">
          <template #header>
            <div class="todo-head">
              <span>待办事项</span>
              <span class="todo-summary-pill" :class="todoTotal > 0 ? 'has-todo' : 'no-todo'">
                {{ todoTotal > 0 ? `共 ${todoTotal} 项待处理` : '暂无待办' }}
              </span>
            </div>
          </template>
          <div v-if="todoList.length === 0" class="todo-empty">当前暂无待处理事项</div>
          <div v-else class="todo-list">
            <div v-for="item in todoList" :key="item.path" class="todo-item" @click="router.push(item.path)">
              <span class="todo-dot" :class="`dot-${item.type}`"></span>
              <span class="todo-text">{{ item.text }}</span>
              <span class="todo-count-pill">{{ item.count }} 项</span>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 双图表区域 -->
    <el-row :gutter="16" class="chart-row">
      <el-col :xs="24" :md="14">
        <el-card shadow="never">
          <template #header><span>近 7 天入库趋势</span></template>
          <div ref="inboundChartRef" class="chart-box" />
        </el-card>
      </el-col>
      <el-col :xs="24" :md="10">
        <el-card shadow="never">
          <template #header><span>物料类别分布</span></template>
          <div ref="categoryChartRef" class="chart-box" />
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import echarts from '@/utils/echarts'
import { getDashboardStatsApi } from '@/api/dashboard'
import { getPurchaseOrderPageApi, getInboundPageApi } from '@/api/purchase'
import { getPickApplicationPageApi } from '@/api/inventory'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const userStore = useUserStore()

const pageOpenTime = ref(new Date().toLocaleString())
const greetingTip = computed(() => {
  const hour = new Date().getHours()
  if (hour >= 6 && hour < 12) return '早上好'
  if (hour >= 12 && hour < 18) return '下午好'
  if (hour >= 18 && hour < 24) return '晚上好'
  return '夜深了'
})

const roleMap = {
  admin: '系统管理员',
  warehouse_admin: '仓库管理员',
  storekeeper: '仓库管理员',
  purchaser: '采购员',
  qc_inspector: '质检员',
  employee: '普通员工'
}
const roleText = computed(() => {
  const roles = userStore.roles || []
  return roles.length ? roles.map(r => roleMap[r] || r).join('、') : '已登录用户'
})

const stats = reactive({
  totalOrders: 0,
  totalInbounds: 0,
  totalOutbounds: 0,
  totalMaterials: 0
})

const todoList = ref([])
const todoTotal = computed(() => todoList.value.reduce((sum, i) => sum + i.count, 0))

async function loadTodos() {
  const items = []
  const tasks = []
  if (userStore.hasPermission('purchase:order:list')) {
    tasks.push(
      getPurchaseOrderPageApi({ pageNum: 1, pageSize: 1, status: 'PENDING' })
        .then(res => {
          const c = res.data?.total || 0
          if (c > 0) items.push({ badge: '采购', type: 'warning', text: '待审批采购订单', count: c, path: '/purchase/purchase-order' })
        })
        .catch(() => {})
    )
  }
  if (userStore.hasPermission('inventory:pick:list')) {
    tasks.push(
      getPickApplicationPageApi({ pageNum: 1, pageSize: 1, status: 'PENDING' })
        .then(res => {
          const c = res.data?.total || 0
          if (c > 0) items.push({ badge: '领料', type: 'danger', text: '待审批领料申请', count: c, path: '/inventory/pick-application' })
        })
        .catch(() => {})
    )
  }
  if (userStore.hasPermission('purchase:inbound:list')) {
    tasks.push(
      getInboundPageApi({ pageNum: 1, pageSize: 1, status: 'PENDING_QC' })
        .then(res => {
          const c = res.data?.total || 0
          if (c > 0) items.push({ badge: '质检', type: 'primary', text: '待质检入库单', count: c, path: '/purchase/inbound' })
        })
        .catch(() => {})
    )
  }
  await Promise.all(tasks)
  todoList.value = items
}

const inboundChartRef = ref(null)
const categoryChartRef = ref(null)
let inboundChart = null
let categoryChart = null
let timer = null

function renderCharts(trend = [], categories = []) {
  if (inboundChartRef.value) {
    if (!inboundChart) inboundChart = echarts.init(inboundChartRef.value)
    inboundChart.setOption({
      tooltip: {
        trigger: 'axis',
        backgroundColor: '#ffffff',
        borderColor: '#eaedf2',
        textStyle: { color: '#1f2328', fontSize: 12 }
      },
      grid: { left: 36, right: 16, top: 20, bottom: 28 },
      xAxis: {
        type: 'category',
        boundaryGap: false,
        axisLine: { lineStyle: { color: '#eaedf2' } },
        axisTick: { show: false },
        axisLabel: { color: '#8c959f', fontSize: 11.5 },
        data: trend.map(i => i.date)
      },
      yAxis: {
        type: 'value',
        minInterval: 1,
        splitLine: { lineStyle: { color: '#f1f4f8', type: 'dashed' } },
        axisLabel: { color: '#8c959f', fontSize: 11.5 }
      },
      series: [
        {
          name: '入库单数',
          type: 'line',
          smooth: true,
          symbol: 'circle',
          symbolSize: 6,
          areaStyle: {
            color: {
              type: 'linear',
              x: 0,
              y: 0,
              x2: 0,
              y2: 1,
              colorStops: [
                { offset: 0, color: 'rgba(125, 211, 252, 0.34)' },
                { offset: 1, color: 'rgba(125, 211, 252, 0.02)' }
              ]
            }
          },
          lineStyle: { color: '#60b6ea', width: 2 },
          itemStyle: { color: '#60b6ea', borderColor: '#ffffff', borderWidth: 1.5 },
          data: trend.map(i => i.count)
        }
      ]
    })
  }

  if (categoryChartRef.value) {
    if (!categoryChart) categoryChart = echarts.init(categoryChartRef.value)
    categoryChart.setOption({
      color: ['#7dd3fc', '#6ee7b7', '#c4b5fd', '#fdba74', '#fda4af', '#a5b4fc'],
      tooltip: {
        trigger: 'item',
        backgroundColor: '#ffffff',
        borderColor: '#eaedf2',
        textStyle: { color: '#1f2328', fontSize: 12 }
      },
      legend: {
        bottom: 0,
        type: 'scroll',
        icon: 'circle',
        itemWidth: 8,
        itemHeight: 8,
        textStyle: { color: '#59636e', fontSize: 12 }
      },
      series: [
        {
          name: '物料类别',
          type: 'pie',
          radius: ['52%', '74%'],
          center: ['50%', '44%'],
          itemStyle: { borderColor: '#ffffff', borderWidth: 3 },
          label: { show: false },
          data: categories.map(c => ({ name: c.name || c.category || '未分类', value: c.value ?? c.count ?? 0 }))
        }
      ]
    })
  }
}

async function loadStats() {
  if (document.hidden) return
  try {
    const res = await getDashboardStatsApi()
    const d = res.data || {}
    stats.totalOrders = d.totalOrders ?? 0
    stats.totalInbounds = d.totalInbounds ?? 0
    stats.totalOutbounds = d.totalOutbounds ?? 0
    stats.totalMaterials = d.totalMaterials ?? 0
    renderCharts(d.inboundTrend || [], d.categoryDistribution || [])
  } catch (_) {
    // 忽略轮询瞬时错误
  }
}

function handleResize() {
  inboundChart && inboundChart.resize()
  categoryChart && categoryChart.resize()
}

onMounted(() => {
  loadStats()
  loadTodos()
  timer = window.setInterval(loadStats, 10000)
  document.addEventListener('visibilitychange', loadStats)
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.clearInterval(timer)
  document.removeEventListener('visibilitychange', loadStats)
  window.removeEventListener('resize', handleResize)
  inboundChart && inboundChart.dispose()
  categoryChart && categoryChart.dispose()
})
</script>

<style scoped lang="scss">
.dashboard-wrap {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.welcome-banner {
  background: var(--wms-bg-surface);
  border: 1px solid var(--wms-border);
  border-radius: 16px;
  padding: 24px 28px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 20px;
  box-shadow: var(--wms-shadow-sm);

  .greeting-box {
    font-size: 24px;
    font-weight: 600;
    letter-spacing: -0.02em;
    color: var(--wms-ink);
    margin-bottom: 6px;
  }

  .welcome-sub {
    font-size: 13.5px;
    color: var(--wms-ink-secondary);
    margin-bottom: 16px;
  }

  .welcome-pills {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;

    .pill {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      background: var(--wms-bg-subtle);
      border-radius: 999px;
      padding: 5px 13px;
      font-size: 12.5px;
      color: var(--wms-ink-secondary);

      strong {
        color: var(--wms-ink);
        font-weight: 500;
      }
    }

    .live-dot {
      width: 7px;
      height: 7px;
      border-radius: 50%;
      background: var(--wms-mint-dot);
    }
  }

  .welcome-art {
    flex-shrink: 0;
    opacity: 0.95;
  }
}

.stat-card {
  background: var(--wms-bg-surface);
  border: 1px solid var(--wms-border);
  border-radius: 16px;
  padding: 18px 20px;
  box-shadow: var(--wms-shadow-sm);
  transition: transform 0.16s ease, border-color 0.16s ease;

  &:hover {
    transform: translateY(-1px);
    border-color: var(--wms-border-strong);
  }

  .stat-top {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 10px;
  }

  .stat-label {
    font-size: 13px;
    color: var(--wms-ink-secondary);
    font-weight: 500;
  }

  .stat-number {
    font-size: 28px;
    font-weight: 600;
    letter-spacing: -0.02em;
    color: var(--wms-ink);
    font-variant-numeric: tabular-nums;
  }
}

.stat-pill {
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 500;
}
.pill-mint { background: var(--wms-mint-bg); color: var(--wms-mint-fg); }
.pill-sky { background: var(--wms-sky-bg); color: var(--wms-sky-fg); }
.pill-lavender { background: var(--wms-lavender-bg); color: var(--wms-lavender-fg); }
.pill-peach { background: var(--wms-peach-bg); color: var(--wms-peach-fg); }

.mid-card {
  height: 100%;
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

@media (max-width: 640px) {
  .quick-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

.quick-tile {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 12px 14px;
  border-radius: 12px;
  border: 1px solid transparent;
  background: var(--wms-bg-subtle);
  color: var(--wms-ink);
  font-size: 13.5px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.16s ease;

  &:hover {
    background: var(--wms-bg-hover);
    border-color: var(--wms-border-strong);
  }

  .quick-icon {
    font-size: 15px;
    color: var(--wms-ink-secondary);
  }
}

.todo-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.todo-summary-pill {
  padding: 2px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;

  &.has-todo {
    background: var(--wms-peach-bg);
    color: var(--wms-peach-fg);
  }
  &.no-todo {
    background: var(--wms-mint-bg);
    color: var(--wms-mint-fg);
  }
}

.todo-empty {
  font-size: 13px;
  color: var(--wms-ink-muted);
  padding: 18px 0;
  text-align: center;
}

.todo-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.todo-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--wms-bg-page);
  cursor: pointer;
  transition: background 0.15s ease;

  &:hover {
    background: var(--wms-bg-subtle);
  }

  .todo-dot {
    width: 7px;
    height: 7px;
    border-radius: 50%;
    flex-shrink: 0;
    background: var(--wms-sky-dot);

    &.dot-warning { background: var(--wms-peach-dot); }
    &.dot-danger { background: var(--wms-lavender-dot); }
    &.dot-primary { background: var(--wms-sky-dot); }
  }

  .todo-text {
    flex: 1;
    font-size: 13.5px;
    color: var(--wms-ink);
  }

  .todo-count-pill {
    padding: 2px 10px;
    border-radius: 999px;
    background: var(--wms-bg-surface);
    border: 1px solid var(--wms-border);
    font-size: 12px;
    font-weight: 500;
    color: var(--wms-ink-secondary);
  }
}

.chart-box {
  height: 280px;
  width: 100%;
}
</style>
