<template>
  <div>
    <el-card shadow="never" class="asset-card">
      <template #header>
        <div class="chart-header">
          <span>资产总览</span>
          <span class="asset-sub">现金结余 + 持仓市值（按当前行情）</span>
        </div>
      </template>
      <el-row :gutter="16">
        <el-col :span="6">
          <div class="asset-item">
            <div class="asset-label">总资产</div>
            <div class="asset-value">{{ money(asset.total) }}</div>
          </div>
        </el-col>
        <el-col :span="6">
          <div class="asset-item">
            <div class="asset-label">现金结余</div>
            <div class="asset-value">{{ money(asset.cash) }}</div>
          </div>
        </el-col>
        <el-col :span="6">
          <div class="asset-item">
            <div class="asset-label">持仓市值</div>
            <div class="asset-value">{{ money(asset.marketValue) }}</div>
          </div>
        </el-col>
        <el-col :span="6">
          <div class="asset-item">
            <div class="asset-label">持仓浮动盈亏</div>
            <div class="asset-value" :class="asset.profit >= 0 ? 'up' : 'down'">
              {{ asset.profit > 0 && !store.amountHidden ? '+' : '' }}{{ money(asset.profit) }}
            </div>
          </div>
        </el-col>
      </el-row>
      <el-row :gutter="16" class="asset-extra-row">
        <el-col :span="8">
          <div class="asset-item">
            <div class="asset-label">持仓只数</div>
            <div class="asset-value">{{ asset.count }}</div>
          </div>
        </el-col>
        <el-col :span="8">
          <div class="asset-item">
            <div class="asset-label">持仓成本</div>
            <div class="asset-value">{{ money(asset.cost) }}</div>
          </div>
        </el-col>
        <el-col :span="8">
          <div class="asset-item">
            <div class="asset-label">收益率</div>
            <div class="asset-value" :class="asset.rate >= 0 ? 'up' : 'down'">
              {{ asset.rate > 0 ? '+' : '' }}{{ asset.rate.toFixed(2) }}%
            </div>
          </div>
        </el-col>
      </el-row>
      <div v-if="asset.total > 0" ref="assetPieRef" v-loading="assetLoading" class="chart asset-pie" />
      <el-empty v-if="!assetLoading && asset.total <= 0" description="暂无资产数据" :image-size="70" />
    </el-card>

    <el-card shadow="never" class="budget-card">
      <template #header>
        <div class="chart-header">
          <div>
            <span>月度预算</span>
            <span class="asset-sub budget-sub">{{ currentMonthLabel }} · 预算仅保存在本机</span>
          </div>
          <el-button type="primary" plain size="small" @click="openBudgetDialog">
            {{ hasBudget ? '调整预算' : '设置预算' }}
          </el-button>
        </div>
      </template>
      <div v-loading="loading || trendLoading">
        <el-row :gutter="16">
          <el-col :span="8">
            <div class="budget-item">
              <div class="asset-label">月度预算（元）</div>
              <div class="asset-value">{{ hasBudget ? money(monthlyBudget) : '--' }}</div>
            </div>
          </el-col>
          <el-col :span="8">
            <div class="budget-item">
              <div class="asset-label">本月支出（元）</div>
              <div class="asset-value">{{ hasMonthData ? money(monthExpense) : '--' }}</div>
            </div>
          </el-col>
          <el-col :span="8">
            <div class="budget-item">
              <div class="asset-label">剩余预算（元）</div>
              <div class="asset-value budget-remaining" :class="{ 'is-over': overBudget }">
                {{ hasBudget && hasMonthData ? money(remainingBudget) : '--' }}
              </div>
            </div>
          </el-col>
        </el-row>

        <template v-if="hasBudget && hasMonthData">
          <div class="budget-progress-head">
            <span>预算使用进度</span>
            <span :class="{ 'is-over': overBudget }">{{ budgetUsage }}%</span>
          </div>
          <el-progress
            :percentage="Math.min(budgetUsage, 100)"
            :status="budgetProgressStatus"
            :show-text="false"
          />
          <div class="budget-daily">
            <span>本月剩余 {{ remainingDays }} 天</span>
            <span v-if="!overBudget">日均可用 <b>{{ money(dailyAvailable) }}</b> 元</span>
            <span v-else class="is-over">已超支，暂无可用额度</span>
          </div>
          <el-alert
            v-if="overBudget"
            class="budget-alert"
            title="本月支出已超出预算，请留意后续开销"
            type="error"
            show-icon
            :closable="false"
          />
        </template>
        <div
          v-if="!loading && !trendLoading && (!hasMonthData || !hasBudget || monthExpense === 0)"
          class="budget-empty"
        >
          <span v-if="!hasMonthData">暂无本月收支数据</span>
          <span v-else-if="!hasBudget">尚未设置预算，本月支出仍按实际记录统计</span>
          <span v-else-if="monthExpense === 0">本月暂无支出记录，当前预算全部可用</span>
        </div>
      </div>
    </el-card>

    <el-card shadow="never" class="holdings-card">
      <template #header>
        <div class="chart-header">
          <span>持仓明细</span>
          <span class="asset-sub">按当前行情计算，点击表头排序</span>
        </div>
      </template>
      <el-table
        v-loading="assetLoading"
        :data="holdingRows"
        border
        stripe
        row-key="code"
        empty-text="暂无持仓明细"
      >
        <el-table-column prop="name" label="股票" min-width="150" sortable>
          <template #default="{ row }">
            <span>{{ row.name }}</span>
            <span class="stock-code">{{ row.code }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="quantity" label="数量" width="100" align="right" sortable />
        <el-table-column prop="costPrice" label="成本价" width="110" align="right" sortable>
          <template #default="{ row }">{{ money(row.costPrice) }}</template>
        </el-table-column>
        <el-table-column prop="currentPrice" label="现价" width="110" align="right" sortable>
          <template #default="{ row }">{{ money(row.currentPrice) }}</template>
        </el-table-column>
        <el-table-column prop="marketValue" label="市值" min-width="120" align="right" sortable>
          <template #default="{ row }">{{ money(row.marketValue) }}</template>
        </el-table-column>
        <el-table-column prop="profit" label="盈亏" min-width="120" align="right" sortable>
          <template #default="{ row }">
            <span class="holding-change" :class="changeClass(row.profit)">
              {{ row.profit > 0 && !store.amountHidden ? '+' : '' }}{{ money(row.profit) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="profitRate" label="收益率" width="110" align="right" sortable>
          <template #default="{ row }">
            <span class="holding-change" :class="changeClass(row.profitRate)">
              {{ row.profitRate > 0 ? '+' : '' }}{{ row.profitRate.toFixed(2) }}%
            </span>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-row :gutter="16">
      <el-col :span="8">
        <el-card shadow="never">
          <div class="stat-label">当前登录人</div>
          <div class="stat-value">{{ store.userInfo?.realName || store.userInfo?.username }}</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="never">
          <div class="stat-label">拥有权限码</div>
          <div class="stat-value">{{ store.perms.length }}</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="never">
          <div class="stat-label">可见菜单</div>
          <div class="stat-value">{{ menuCount }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never" class="chart-card">
      <template #header>
        <div class="chart-header">
          <span>近 {{ trendMonths }} 个月收支趋势</span>
          <el-radio-group v-model="trendMonths" size="small" @change="loadTrend">
            <el-radio-button :value="6">6 个月</el-radio-button>
            <el-radio-button :value="12">12 个月</el-radio-button>
          </el-radio-group>
        </div>
      </template>
      <div ref="trendRef" v-loading="loading || trendLoading" class="chart" />
      <el-empty v-if="!loading && !trendLoading && isEmpty(trendData)" description="暂无收支趋势数据" :image-size="80" />
    </el-card>

    <el-row :gutter="16">
      <el-col :span="12">
        <el-card shadow="never" class="chart-card">
          <template #header>近 7 天收支</template>
          <div ref="weeklyRef" v-loading="loading" class="chart" />
          <el-empty v-if="!loading && isEmpty(weeklyData)" description="近 7 天暂无收支记录" :image-size="80" />
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never" class="chart-card">
          <template #header>分类占比</template>
          <div ref="pieRef" v-loading="loading" class="chart" />
          <el-empty v-if="!loading && isEmpty(pieData)" description="暂无分类数据" :image-size="80" />
        </el-card>
      </el-col>
    </el-row>

    <el-dialog v-model="budgetDialogVisible" title="设置月度预算" width="420px">
      <el-form label-width="90px" @submit.prevent>
        <el-form-item label="预算金额">
          <el-input-number
            v-model="budgetDraft"
            :min="0.01"
            :max="999999999.99"
            :precision="2"
            :step="100"
            controls-position="right"
            style="width: 220px"
          />
          <span class="budget-unit">元</span>
        </el-form-item>
      </el-form>
      <div class="budget-dialog-tip">预算仅保存在当前浏览器，不会上传或修改收支记录。</div>
      <template #footer>
        <el-button v-if="hasBudget" type="danger" plain @click="clearBudget">清除预算</el-button>
        <el-button @click="budgetDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveBudget">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import * as echarts from 'echarts'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/store/user'
import { categoryPie, monthlyTrend, statRecords, weeklyBar } from '@/api/finance'
import { listWatchlist } from '@/api/stock'

const store = useUserStore()
const loading = ref(false)
const trendRef = ref(null)
const weeklyRef = ref(null)
const pieRef = ref(null)
const trendData = ref([])
const weeklyData = ref([])
const pieData = ref([])
const trendMonths = ref(6)
const trendLoading = ref(false)
const assetPieRef = ref(null)
const assetLoading = ref(false)
const holdingRows = ref([])
const asset = reactive({ cash: 0, marketValue: 0, count: 0, cost: 0, profit: 0, rate: 0, total: 0 })
let charts = []
let trendChart = null
let resizeTimer = null

const BUDGET_KEY = 'stock_dashboard_monthly_budget'
const monthlyBudget = ref(loadMonthlyBudget())
const budgetDraft = ref(null)
const budgetDialogVisible = ref(false)

const currentMonthPoint = computed(() => trendData.value[trendData.value.length - 1] || null)
const hasMonthData = computed(() => Boolean(currentMonthPoint.value))
const currentMonthLabel = computed(() => currentMonthPoint.value?.label || '本月')
const monthExpense = computed(() => Number(currentMonthPoint.value?.expense || 0))
const hasBudget = computed(() => monthlyBudget.value > 0)
const remainingBudget = computed(() => monthlyBudget.value - monthExpense.value)
const overBudget = computed(() => hasBudget.value && remainingBudget.value < 0)
const budgetUsage = computed(() => {
  if (!hasBudget.value) return 0
  return Number(((monthExpense.value / monthlyBudget.value) * 100).toFixed(1))
})
const budgetProgressStatus = computed(() => {
  if (overBudget.value) return 'exception'
  return budgetUsage.value >= 80 ? 'warning' : 'success'
})

// 本月剩余天数（含今天）与日均可用预算
const remainingDays = computed(() => {
  const now = new Date()
  const daysInMonth = new Date(now.getFullYear(), now.getMonth() + 1, 0).getDate()
  return daysInMonth - now.getDate() + 1
})
const dailyAvailable = computed(() => {
  if (!hasBudget.value || !hasMonthData.value || overBudget.value) return 0
  return remainingBudget.value / remainingDays.value
})

function loadMonthlyBudget() {
  try {
    const value = Number(localStorage.getItem(BUDGET_KEY))
    return Number.isFinite(value) && value > 0 ? value : 0
  } catch (e) {
    return 0
  }
}

function openBudgetDialog() {
  budgetDraft.value = hasBudget.value ? monthlyBudget.value : null
  budgetDialogVisible.value = true
}

function saveBudget() {
  const value = Number(budgetDraft.value)
  if (!Number.isFinite(value) || value <= 0) {
    ElMessage.warning('请输入大于 0 的预算金额')
    return
  }
  const normalized = Number(value.toFixed(2))
  if (normalized < 0.01 || normalized > 999999999.99) {
    ElMessage.warning('预算金额范围为 0.01 至 999,999,999.99 元')
    return
  }
  try {
    localStorage.setItem(BUDGET_KEY, String(normalized))
    monthlyBudget.value = normalized
    budgetDialogVisible.value = false
    ElMessage.success('月度预算已保存')
  } catch (e) {
    ElMessage.error('预算保存失败，请检查浏览器存储权限')
  }
}

async function clearBudget() {
  try {
    await ElMessageBox.confirm('清除后本月预算进度与日均额度将不再展示，确定清除吗？', '清除月度预算', {
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    localStorage.removeItem(BUDGET_KEY)
    monthlyBudget.value = 0
    budgetDialogVisible.value = false
    ElMessage.success('已清除月度预算')
  } catch (e) {
    ElMessage.error('清除失败，请检查浏览器存储权限')
  }
}

const menuCount = computed(() => {
  let count = 0
  const walk = (nodes) => {
    (nodes || []).forEach((node) => {
      if (node.type === 2) count += 1
      if (node.children && node.children.length) walk(node.children)
    })
  }
  walk(store.menuTree)
  return count
})

// 空数据判断：数组为空，或所有数值项加起来都是 0
function isEmpty(list) {
  if (!list || !list.length) return true
  return list.every((item) => !Number(item.income) && !Number(item.expense) && !Number(item.value))
}

function moneyAxis() {
  return {
    type: 'value',
    axisLabel: { show: !store.amountHidden, formatter: (v) => Number(v).toLocaleString('zh-CN') }
  }
}

function lineOption(points) {
  return {
    tooltip: {
      trigger: 'axis',
      valueFormatter: (v) => store.amountHidden ? '****' : `${Number(v || 0).toLocaleString('zh-CN')} 元`
    },
    legend: { data: ['收入', '支出'], right: 0 },
    grid: { left: 10, right: 10, bottom: 0, top: 36, containLabel: true },
    xAxis: { type: 'category', data: points.map((p) => p.label) },
    yAxis: moneyAxis(),
    series: [
      {
        name: '收入',
        type: 'line',
        smooth: true,
        showSymbol: false,
        data: points.map((p) => Number(p.income || 0)),
        itemStyle: { color: '#16a34a' }
      },
      {
        name: '支出',
        type: 'line',
        smooth: true,
        showSymbol: false,
        data: points.map((p) => Number(p.expense || 0)),
        itemStyle: { color: '#dc2626' }
      }
    ]
  }
}

function barOption(points) {
  return {
    tooltip: {
      trigger: 'axis',
      valueFormatter: (v) => store.amountHidden ? '****' : `${Number(v || 0).toLocaleString('zh-CN')} 元`
    },
    legend: { data: ['收入', '支出'], right: 0 },
    grid: { left: 10, right: 10, bottom: 0, top: 36, containLabel: true },
    xAxis: { type: 'category', data: points.map((p) => p.label) },
    yAxis: moneyAxis(),
    series: [
      { name: '收入', type: 'bar', data: points.map((p) => Number(p.income || 0)), itemStyle: { color: '#16a34a' } },
      { name: '支出', type: 'bar', data: points.map((p) => Number(p.expense || 0)), itemStyle: { color: '#dc2626' } }
    ]
  }
}

function pieOption(points) {
  return {
    tooltip: {
      trigger: 'item',
      formatter: (p) => `${p.name}<br/>${store.amountHidden ? '****' : Number(p.value || 0).toLocaleString('zh-CN')} 元（${p.percent}%）`
    },
    legend: { bottom: 0, type: 'scroll' },
    series: [
      {
        type: 'pie',
        radius: ['40%', '60%'],
        center: ['50%', '42%'],
        avoidLabelOverlap: true,
        label: { formatter: '{b}\n{d}%' },
        data: points.map((p) => ({ name: p.name, value: Number(p.value || 0) }))
      }
    ]
  }
}

function renderChart(container, option) {
  if (!container) return
  const chart = echarts.getInstanceByDom(container) || echarts.init(container)
  chart.setOption(option, true)
  if (!charts.includes(chart)) charts.push(chart)
}

// 窗口连续拖动会高频触发 resize，加 200ms 防抖
function onResize() {
  if (resizeTimer) clearTimeout(resizeTimer)
  resizeTimer = setTimeout(() => {
    charts.forEach((chart) => chart.resize())
    resizeTimer = null
  }, 200)
}

// 趋势图复用同一个实例，切换月份时只更新数据，避免重复初始化
function renderTrend() {
  if (!trendRef.value) return
  if (!trendChart) {
    trendChart = echarts.init(trendRef.value)
    charts.push(trendChart)
  }
  trendChart.setOption(lineOption(trendData.value), true)
}

async function loadCharts() {
  loading.value = true
  try {
    const [trend, weekly, pie] = await Promise.all([
      monthlyTrend(trendMonths.value),
      weeklyBar(),
      categoryPie({})
    ])
    trendData.value = trend || []
    weeklyData.value = weekly || []
    pieData.value = pie || []
    renderTrend()
    renderChart(weeklyRef.value, barOption(weeklyData.value))
    renderChart(pieRef.value, pieOption(pieData.value))
  } finally {
    loading.value = false
  }
}

// 切换 6/12 个月：只重新拉取并重绘趋势图
async function loadTrend() {
  if (trendLoading.value) return
  trendLoading.value = true
  try {
    const trend = await monthlyTrend(trendMonths.value)
    trendData.value = trend || []
    renderTrend()
  } finally {
    trendLoading.value = false
  }
}

// ---------- 资产总览：现金结余 + 持仓市值 ----------
const POS_KEY = 'stock_watch_positions'

function money(value) {
  if (store.amountHidden) return '****'
  return Number(value || 0).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  })
}

function changeClass(value) {
  if (value > 0) return 'up'
  if (value < 0) return 'down'
  return 'flat'
}

function loadPositions() {
  try {
    return JSON.parse(localStorage.getItem(POS_KEY) || '{}') || {}
  } catch (e) {
    return {}
  }
}

async function loadAsset() {
  assetLoading.value = true
  try {
    const [stat, watchRows] = await Promise.all([
      statRecords({}),
      listWatchlist().catch(() => [])
    ])
    const positions = loadPositions()
    const nextHoldings = []
    let count = 0
    let marketValue = 0
    let cost = 0
    ;(watchRows || []).forEach((row) => {
      const code = row.stock?.code
      const pos = positions[code]
      const price = Number(row.stock?.price)
      if (!pos || !(Number(pos.cost) > 0) || !(Number(pos.qty) > 0) || !Number.isFinite(price)) return
      const quantity = Number(pos.qty)
      const costPrice = Number(pos.cost)
      const holdingMarketValue = price * quantity
      const holdingCost = costPrice * quantity
      const profit = holdingMarketValue - holdingCost
      nextHoldings.push({
        code,
        name: row.stock?.name || code,
        quantity,
        costPrice,
        currentPrice: price,
        marketValue: holdingMarketValue,
        profit,
        profitRate: (profit / holdingCost) * 100
      })
      count += 1
      marketValue += holdingMarketValue
      cost += holdingCost
    })
    holdingRows.value = nextHoldings
    const cash = Number(stat?.balance || 0)
    asset.cash = cash
    asset.marketValue = marketValue
    asset.count = count
    asset.cost = cost
    asset.profit = marketValue - cost
    asset.rate = cost > 0 ? (asset.profit / cost) * 100 : 0
    asset.total = cash + marketValue
    await nextTick()
    if (asset.total > 0) renderAssetPie()
  } finally {
    assetLoading.value = false
  }
}

function renderAssetPie() {
  if (!assetPieRef.value) return
  const data = []
  if (asset.cash > 0) data.push({ name: '现金结余', value: Number(asset.cash.toFixed(2)) })
  if (asset.marketValue > 0) data.push({ name: '持仓市值', value: Number(asset.marketValue.toFixed(2)) })
  renderChart(assetPieRef.value, {
    tooltip: {
      trigger: 'item',
      formatter: (p) => `${p.name}<br/>${store.amountHidden ? '****' : Number(p.value || 0).toLocaleString('zh-CN')} 元（${p.percent}%）`
    },
    legend: { bottom: 0 },
    series: [
      {
        type: 'pie',
        radius: ['45%', '65%'],
        center: ['50%', '45%'],
        label: { formatter: '{b}\n{d}%' },
        data
      }
    ]
  })
}

// 隐私切换只重绘已有数据，不重新请求接口
watch(() => store.amountHidden, () => {
  renderTrend()
  renderChart(weeklyRef.value, barOption(weeklyData.value))
  renderChart(pieRef.value, pieOption(pieData.value))
  renderAssetPie()
})

onMounted(async () => {
  await Promise.all([loadCharts(), loadAsset()])
  window.addEventListener('resize', onResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  if (resizeTimer) clearTimeout(resizeTimer)
  charts.forEach((chart) => chart.dispose())
  charts = []
  trendChart = null
})
</script>

<style scoped>
.asset-card {
  margin-bottom: 16px;
  border: 1px solid #e2e6fb;
  background: linear-gradient(135deg, #ffffff 0%, #f6f7ff 55%, #eef2ff 100%);
}

.asset-sub {
  font-size: 12px;
  color: #94a3b8;
}

.asset-item {
  padding-left: 16px;
  border-left: 1px solid #e2e8f0;
}

.asset-extra-row {
  margin-top: 20px;
}

.asset-card :deep(.el-col:first-child .asset-item) {
  padding-left: 0;
  border-left: none;
}

.asset-label {
  font-size: 12px;
  color: #64748b;
}

.asset-value {
  margin-top: 6px;
  font-size: 22px;
  font-weight: 700;
  color: #1f2937;
  font-variant-numeric: tabular-nums;
}

.asset-value.up {
  color: #f56c6c;
}

.asset-value.down {
  color: #67c23a;
}

.asset-pie {
  height: 240px;
  margin-top: 8px;
}

.budget-card {
  margin-bottom: 16px;
}

.budget-sub {
  margin-left: 12px;
}

.budget-item {
  padding-bottom: 20px;
}

.budget-remaining.is-over,
.budget-progress-head .is-over {
  color: var(--el-color-danger);
}

.budget-progress-head {
  display: flex;
  justify-content: space-between;
  margin-bottom: 8px;
  font-size: 13px;
  color: var(--el-text-color-regular);
}

.budget-alert {
  margin-top: 16px;
}

.budget-daily {
  display: flex;
  justify-content: space-between;
  margin-top: 10px;
  font-size: 13px;
  color: var(--el-text-color-regular);
}

.budget-daily b {
  font-weight: 600;
}

.budget-daily .is-over {
  color: var(--el-color-danger);
}

.budget-empty {
  margin-top: 12px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.budget-unit {
  margin-left: 8px;
  color: var(--el-text-color-regular);
}

.budget-dialog-tip {
  margin: -8px 0 0 90px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.holdings-card {
  margin-bottom: 16px;
}

.holdings-card :deep(.el-table .cell) {
  font-variant-numeric: tabular-nums;
}

.stock-code {
  margin-left: 8px;
  font-size: 12px;
  color: #909399;
}

.holding-change.up {
  color: #f56c6c;
}

.holding-change.down {
  color: #67c23a;
}

.holding-change.flat {
  color: #606266;
}

.stat-label {
  font-size: 13px;
  color: #909399;
}

.stat-value {
  margin-top: 8px;
  font-size: 24px;
  font-weight: 600;
}

.chart-card {
  margin-top: 16px;
}

.chart-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.chart {
  height: 300px;
}

.chart-card :deep(.el-empty) {
  padding: 24px 0;
}
</style>
