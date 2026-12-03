<template>
  <div>
    <el-card shadow="never" class="tool-card">
      <el-form :inline="true" @submit.prevent>
        <el-form-item label="股票代码">
          <el-input
            v-model="code"
            placeholder="输入 6 位代码，如 600519"
            clearable
            style="width: 220px"
            @keyup.enter="onAdd"
          />
        </el-form-item>
        <el-form-item label="筛选">
          <el-input
            v-model="keyword"
            placeholder="按代码或名称过滤"
            clearable
            style="width: 180px"
          />
        </el-form-item>
        <el-form-item>
          <el-button v-permission="'stock:watch:add'" type="primary" :loading="adding" @click="onAdd">
            加入自选
          </el-button>
          <el-button :loading="loading" @click="load">刷新行情</el-button>
          <el-button
            v-permission="'stock:watch:delete'"
            type="danger"
            plain
            :disabled="!selection.length"
            :loading="removing"
            @click="onBatchRemove"
          >
            批量移除{{ selection.length ? `（${selection.length}）` : '' }}
          </el-button>
        </el-form-item>
      </el-form>
      <div class="hint">自选列表按加入顺序展示，行情与评分在每次查询时实时刷新，最多 50 只。</div>
    </el-card>

    <el-card v-if="positionSummary.count" shadow="never" class="pos-summary-card">
      <el-row :gutter="16">
        <el-col :span="6">
          <div class="summary-label">持仓只数</div>
          <div class="summary-value">{{ positionSummary.count }}</div>
        </el-col>
        <el-col :span="6">
          <div class="summary-label">持仓成本</div>
          <div class="summary-value">{{ format(positionSummary.cost, 2) }}</div>
        </el-col>
        <el-col :span="6">
          <div class="summary-label">持仓市值</div>
          <div class="summary-value">{{ format(positionSummary.marketValue, 2) }}</div>
        </el-col>
        <el-col :span="6">
          <div class="summary-label">浮动盈亏 / 收益率</div>
          <div class="summary-value" :class="changeClass(positionSummary.profit)">
            {{ positionSummary.profit > 0 ? '+' : '' }}{{ format(positionSummary.profit, 2) }}
            <span class="summary-rate">
              {{ positionSummary.rate > 0 ? '+' : '' }}{{ format(positionSummary.rate, 2) }}%
            </span>
          </div>
        </el-col>
      </el-row>
    </el-card>

    <el-card shadow="never">
      <el-table
        v-loading="loading"
        :data="filteredRows"
        border
        stripe
        empty-text="还没有自选股，输入股票代码加入"
        @selection-change="onSelectionChange"
      >
        <el-table-column type="selection" width="48" />
        <el-table-column type="index" label="#" width="56" />
        <el-table-column prop="stock.code" label="代码" width="100" />
        <el-table-column prop="stock.name" label="名称" width="120" />
        <el-table-column prop="stock.price" label="最新价" width="110" sortable>
          <template #default="{ row }">{{ format(row.stock.price, 2) }}</template>
        </el-table-column>
        <el-table-column prop="stock.changePercent" label="涨跌幅" width="110" sortable>
          <template #default="{ row }">
            <span :class="changeClass(row.stock.changePercent)">
              {{ format(row.stock.changePercent, 2) }}%
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="stock.pe" label="市盈率" width="100" sortable>
          <template #default="{ row }">{{ format(row.stock.pe, 2) }}</template>
        </el-table-column>
        <el-table-column prop="stock.pb" label="市净率" width="100" sortable>
          <template #default="{ row }">{{ format(row.stock.pb, 2) }}</template>
        </el-table-column>
        <el-table-column prop="stock.roe" label="ROE(%)" width="110" sortable>
          <template #default="{ row }">{{ format(row.stock.roe, 2) }}</template>
        </el-table-column>
        <el-table-column prop="score" label="综合评分" width="110" sortable>
          <template #default="{ row }">{{ format(row.score, 2) }}</template>
        </el-table-column>
        <el-table-column label="成本价" width="100">
          <template #default="{ row }">{{ positionOf(row.stock.code)?.cost ? format(positionOf(row.stock.code).cost, 2) : '—' }}</template>
        </el-table-column>
        <el-table-column label="持仓数量" width="100">
          <template #default="{ row }">{{ positionOf(row.stock.code)?.qty ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="浮动盈亏" width="120">
          <template #default="{ row }">
            <span v-if="profitOf(row) !== null" :class="changeClass(profitOf(row))">
              {{ profitOf(row) > 0 ? '+' : '' }}{{ format(profitOf(row), 2) }}
            </span>
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column label="收益率" width="100">
          <template #default="{ row }">
            <span v-if="profitRateOf(row) !== null" :class="changeClass(profitRateOf(row))">
              {{ profitRateOf(row) > 0 ? '+' : '' }}{{ format(profitRateOf(row), 2) }}%
            </span>
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column prop="reason" label="命中理由" min-width="220" show-overflow-tooltip />
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openPosition(row)">持仓</el-button>
            <el-button link type="primary" @click="onDiagnose(row)">诊断</el-button>
            <el-button
              v-permission="'stock:watch:delete'"
              link
              type="danger"
              @click="onRemove(row)"
            >
              移除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-drawer v-model="diagVisible" :title="diagTitle" size="420px" destroy-on-close>
      <div v-loading="diagLoading" class="diag">
        <template v-if="analysis">
          <el-descriptions :column="2" border class="diag-summary">
            <el-descriptions-item label="最新价">{{ format(analysis.stock?.price, 2) }}</el-descriptions-item>
            <el-descriptions-item label="涨跌幅">
              <span :class="changeClass(analysis.stock?.changePercent)">
                {{ format(analysis.stock?.changePercent, 2) }}%
              </span>
            </el-descriptions-item>
            <el-descriptions-item label="市盈率">{{ format(analysis.stock?.pe, 2) }}</el-descriptions-item>
            <el-descriptions-item label="市净率">{{ format(analysis.stock?.pb, 2) }}</el-descriptions-item>
            <el-descriptions-item label="ROE(%)">{{ format(analysis.stock?.roe, 2) }}</el-descriptions-item>
          </el-descriptions>
          <el-descriptions :column="1" border class="diag-summary">
            <el-descriptions-item label="综合评分">{{ format(analysis.score, 2) }}</el-descriptions-item>
            <el-descriptions-item label="评级">
              <el-tag :type="ratingType(analysis.rating)">{{ analysis.rating }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="估值评价">{{ analysis.valuation || '—' }}</el-descriptions-item>
            <el-descriptions-item label="盈利评价">{{ analysis.profitability || '—' }}</el-descriptions-item>
          </el-descriptions>
          <div class="diag-section-title">风险提示</div>
          <ul v-if="analysis.risks && analysis.risks.length" class="diag-list">
            <li v-for="(risk, index) in analysis.risks" :key="index">{{ risk }}</li>
          </ul>
          <el-empty v-else description="暂无风险提示" :image-size="70" />
          <div class="diag-section-title">操作建议</div>
          <ul v-if="analysis.suggestions && analysis.suggestions.length" class="diag-list">
            <li v-for="(suggestion, index) in analysis.suggestions" :key="index">{{ suggestion }}</li>
          </ul>
          <el-empty v-else description="暂无操作建议" :image-size="70" />
        </template>
      </div>
    </el-drawer>

    <el-dialog v-model="posVisible" :title="posTitle" width="380px">
      <el-form label-width="80px" @submit.prevent>
        <el-form-item label="成本价">
          <el-input-number
            v-model="posForm.cost"
            :min="0"
            :precision="2"
            :step="0.01"
            placeholder="买入均价"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="持仓数量">
          <el-input-number
            v-model="posForm.qty"
            :min="0"
            :step="100"
            placeholder="持有股数"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="posVisible = false">取消</el-button>
        <el-button v-if="positionOf(posForm.code)" type="danger" plain @click="clearPosition">清除</el-button>
        <el-button type="primary" @click="savePosition">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { addWatch, analyzeStock, listWatchlist, removeWatch } from '@/api/stock'

const loading = ref(false)
const adding = ref(false)
const removing = ref(false)
const code = ref('')
const keyword = ref('')
const rows = ref([])
const selection = ref([])

// 按代码或名称过滤，列表最多 50 只，前端过滤即可
const filteredRows = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) return rows.value
  return rows.value.filter((row) => {
    const stock = row.stock || {}
    return String(stock.code || '').includes(kw) || String(stock.name || '').toLowerCase().includes(kw)
  })
})

const diagVisible = ref(false)
const diagLoading = ref(false)
const diagTitle = ref('个股诊断')
const analysis = ref(null)

const RATING_TYPES = {
  强烈推荐: 'success',
  推荐: 'success',
  中性: 'info',
  谨慎: 'warning',
  回避: 'danger'
}

function ratingType(rating) {
  return RATING_TYPES[rating] || 'info'
}

// ---------- 持仓盈亏（成本价/数量保存在本地） ----------
const POS_KEY = 'stock_watch_positions'

function loadPositions() {
  try {
    return JSON.parse(localStorage.getItem(POS_KEY) || '{}') || {}
  } catch (e) {
    return {}
  }
}

const positions = ref(loadPositions())
const posVisible = ref(false)
const posForm = reactive({ code: '', name: '', cost: null, qty: null })
const posTitle = computed(() => `${posForm.name}（${posForm.code}）持仓成本`)

function positionOf(code) {
  return positions.value[code] || null
}

// 汇总当前列表中已录入持仓的股票：成本、市值、浮动盈亏与收益率
const positionSummary = computed(() => {
  let count = 0
  let cost = 0
  let marketValue = 0
  rows.value.forEach((row) => {
    const pos = positionOf(row.stock.code)
    const price = Number(row.stock.price)
    if (!pos || !(Number(pos.cost) > 0) || !(Number(pos.qty) > 0) || !Number.isFinite(price)) return
    count += 1
    cost += Number(pos.cost) * Number(pos.qty)
    marketValue += price * Number(pos.qty)
  })
  const profit = marketValue - cost
  const rate = cost > 0 ? (profit / cost) * 100 : 0
  return { count, cost, marketValue, profit, rate }
})

function profitOf(row) {
  const pos = positionOf(row.stock.code)
  const price = Number(row.stock.price)
  if (!pos || !(Number(pos.cost) > 0) || !(Number(pos.qty) > 0) || !Number.isFinite(price)) return null
  return (price - Number(pos.cost)) * Number(pos.qty)
}

function profitRateOf(row) {
  const pos = positionOf(row.stock.code)
  const price = Number(row.stock.price)
  if (!pos || !(Number(pos.cost) > 0) || !Number.isFinite(price)) return null
  return ((price - Number(pos.cost)) / Number(pos.cost)) * 100
}

function openPosition(row) {
  const pos = positionOf(row.stock.code)
  posForm.code = row.stock.code
  posForm.name = row.stock.name
  posForm.cost = pos ? Number(pos.cost) : null
  posForm.qty = pos ? Number(pos.qty) : null
  posVisible.value = true
}

function savePosition() {
  const cost = Number(posForm.cost)
  const qty = Number(posForm.qty)
  if (!(cost > 0) || !(qty > 0)) {
    ElMessage.warning('请填写大于 0 的成本价和持仓数量')
    return
  }
  positions.value[posForm.code] = { cost, qty }
  localStorage.setItem(POS_KEY, JSON.stringify(positions.value))
  ElMessage.success('持仓成本已保存')
  posVisible.value = false
}

function clearPosition() {
  delete positions.value[posForm.code]
  localStorage.setItem(POS_KEY, JSON.stringify(positions.value))
  ElMessage.success('持仓成本已清除')
  posVisible.value = false
}

function format(value, digits) {
  return Number.isFinite(Number(value)) ? Number(value).toFixed(digits) : '—'
}

function changeClass(value) {
  const num = Number(value)
  if (!Number.isFinite(num) || num === 0) return 'flat'
  return num > 0 ? 'up' : 'down'
}

async function load() {
  if (loading.value) return
  loading.value = true
  try {
    rows.value = await listWatchlist()
  } catch (e) {
    rows.value = []
  } finally {
    loading.value = false
  }
}

async function onAdd() {
  if (adding.value) return
  const value = code.value.trim()
  if (!/^\d{6}$/.test(value)) {
    ElMessage.warning('请输入 6 位数字股票代码')
    return
  }
  adding.value = true
  try {
    await addWatch(value)
    ElMessage.success('已加入自选')
    code.value = ''
    await load()
  } finally {
    adding.value = false
  }
}

async function onDiagnose(row) {
  if (diagLoading.value) return
  diagVisible.value = true
  diagLoading.value = true
  analysis.value = null
  diagTitle.value = `${row.stock.name}（${row.stock.code}）个股诊断`
  try {
    analysis.value = await analyzeStock(row.stock.code)
  } catch (e) {
    ElMessage.error('诊断失败，请稍后重试')
    diagVisible.value = false
  } finally {
    diagLoading.value = false
  }
}

function onSelectionChange(rows) {
  selection.value = rows
}

async function onBatchRemove() {
  if (removing.value || !selection.value.length) return
  const codes = selection.value.map((row) => row.stock.code)
  const names = selection.value.map((row) => row.stock.name).join('、')
  try {
    await ElMessageBox.confirm(`确定把 ${names} 共 ${codes.length} 只股票移出自选吗？`, '批量移除', {
      type: 'warning'
    })
  } catch (e) {
    return
  }
  removing.value = true
  try {
    const results = await Promise.allSettled(codes.map((code) => removeWatch(code)))
    const failed = results.filter((item) => item.status === 'rejected').length
    if (failed === 0) {
      ElMessage.success(`已移除 ${codes.length} 只自选股`)
    } else {
      ElMessage.warning(`已移除 ${codes.length - failed} 只，${failed} 只移除失败`)
    }
    await load()
  } finally {
    removing.value = false
  }
}

async function onRemove(row) {
  try {
    await ElMessageBox.confirm(`确定把 ${row.stock.name}（${row.stock.code}）移出自选吗？`, '移除自选', {
      type: 'warning'
    })
  } catch (e) {
    return
  }
  await removeWatch(row.stock.code)
  ElMessage.success('已移除')
  await load()
}

onMounted(load)
</script>

<style scoped>
.tool-card {
  margin-bottom: 16px;
}

.pos-summary-card {
  margin-bottom: 16px;
}

.summary-label {
  font-size: 13px;
  color: #909399;
}

.summary-value {
  margin-top: 6px;
  font-size: 20px;
  font-weight: 600;
}

.summary-rate {
  margin-left: 4px;
  font-size: 14px;
  font-weight: 500;
}

.tool-card :deep(.el-form-item) {
  margin-bottom: 0;
}

.hint {
  margin-top: 10px;
  font-size: 12px;
  color: #909399;
}

.up {
  color: #f56c6c;
}

.down {
  color: #67c23a;
}

.flat {
  color: #606266;
}

.diag {
  min-height: 120px;
}

.diag-summary {
  margin-bottom: 12px;
}

.diag-section-title {
  margin: 18px 0 8px;
  font-weight: 600;
}

.diag-list {
  margin: 0;
  padding-left: 18px;
  color: #606266;
  line-height: 1.9;
}
</style>
