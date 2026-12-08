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
      <div class="pos-summary-head">
        <span class="pos-summary-title">持仓汇总</span>
        <span class="pos-summary-sub">共 {{ positionSummary.count }} 只 · 按当前行情实时计算</span>
      </div>
      <el-row :gutter="16">
        <el-col :span="6">
          <div class="summary-item">
            <div class="summary-label">持仓只数</div>
            <div class="summary-value">{{ positionSummary.count }}</div>
          </div>
        </el-col>
        <el-col :span="6">
          <div class="summary-item">
            <div class="summary-label">持仓成本</div>
            <div class="summary-value">{{ format(positionSummary.cost, 2) }}</div>
          </div>
        </el-col>
        <el-col :span="6">
          <div class="summary-item">
            <div class="summary-label">持仓市值</div>
            <div class="summary-value">{{ format(positionSummary.marketValue, 2) }}</div>
          </div>
        </el-col>
        <el-col :span="6">
          <div class="summary-item">
            <div class="summary-label">浮动盈亏</div>
            <div class="summary-value summary-profit" :class="changeClass(positionSummary.profit)">
              {{ positionSummary.profit > 0 ? '+' : '' }}{{ format(positionSummary.profit, 2) }}
              <span class="summary-rate">
                {{ positionSummary.rate > 0 ? '+' : '' }}{{ format(positionSummary.rate, 2) }}%
              </span>
            </div>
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
        :row-class-name="rowClassName"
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
        <el-table-column label="目标/止损" width="150">
          <template #default="{ row }">
            <div v-if="targetOf(row.stock.code)" class="target-cell">
              <div class="target-line">
                <span class="target-label hit">目标</span>
                <span>{{ targetOf(row.stock.code).target ? format(targetOf(row.stock.code).target, 2) : '—' }}</span>
              </div>
              <div class="target-line">
                <span class="target-label stop">止损</span>
                <span>{{ targetOf(row.stock.code).stop ? format(targetOf(row.stock.code).stop, 2) : '—' }}</span>
              </div>
              <el-tag
                v-if="alertStatus(row)"
                :type="alertStatus(row).type === 'target' ? 'success' : 'danger'"
                size="small"
                effect="dark"
                class="target-tag"
              >
                {{ alertStatus(row).text }}
              </el-tag>
            </div>
            <span v-else class="target-empty">—</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openPosition(row)">持仓</el-button>
            <el-button link type="primary" @click="openTarget(row)">提醒</el-button>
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

    <el-dialog v-model="posVisible" :title="posTitle" width="400px" class="pos-dialog">
      <div class="pos-price-banner">
        <span class="pos-price-label">当前最新价</span>
        <span class="pos-price-value">{{ format(posForm.price, 2) }}</span>
      </div>
      <el-form label-width="80px" @submit.prevent>
        <el-form-item label="成本价">
          <el-input-number
            v-model="posForm.cost"
            :min="0"
            :precision="2"
            :step="0.01"
            :controls="false"
            placeholder="默认当前价，可改为买入价"
            class="pos-input"
          />
        </el-form-item>
        <el-form-item label="持仓数量">
          <el-input-number
            v-model="posForm.qty"
            :min="0"
            :step="100"
            :controls="false"
            placeholder="持有股数"
            class="pos-input"
          />
        </el-form-item>
      </el-form>
      <div class="pos-tip">成本价默认等于当前价，可手动改为你的实际买入均价</div>
      <template #footer>
        <el-button @click="posVisible = false">取消</el-button>
        <el-button v-if="positionOf(posForm.code)" type="danger" plain @click="clearPosition">清除</el-button>
        <el-button type="primary" @click="savePosition">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="targetVisible" :title="targetTitle" width="400px" class="pos-dialog">
      <div class="pos-price-banner">
        <span class="pos-price-label">当前最新价</span>
        <span class="pos-price-value">{{ format(targetForm.price, 2) }}</span>
      </div>
      <el-form label-width="80px" @submit.prevent>
        <el-form-item label="目标价">
          <el-input-number
            v-model="targetForm.target"
            :min="0"
            :precision="2"
            :step="0.01"
            :controls="false"
            placeholder="涨到该价提醒"
            class="pos-input"
          />
        </el-form-item>
        <el-form-item label="止损价">
          <el-input-number
            v-model="targetForm.stop"
            :min="0"
            :precision="2"
            :step="0.01"
            :controls="false"
            placeholder="跌到该价提醒"
            class="pos-input"
          />
        </el-form-item>
      </el-form>
      <div class="pos-tip">现价达到目标价或跌破止损价时，列表会高亮该行并显示「到目标 / 破止损」标记</div>
      <template #footer>
        <el-button @click="targetVisible = false">取消</el-button>
        <el-button v-if="targetOf(targetForm.code)" type="danger" plain @click="clearTarget">清除</el-button>
        <el-button type="primary" @click="saveTarget">保存</el-button>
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
const posForm = reactive({ code: '', name: '', price: null, cost: null, qty: null })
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
  const price = Number(row.stock.price)
  posForm.code = row.stock.code
  posForm.name = row.stock.name
  posForm.price = Number.isFinite(price) ? price : null
  // 未保存过持仓时默认带出当前最新价，可手动改成实际买入价
  posForm.cost = pos ? Number(pos.cost) : posForm.price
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

// ---------- 目标价 / 止损价提醒（保存在本地） ----------
const TARGET_KEY = 'stock_watch_targets'

function loadTargets() {
  try {
    return JSON.parse(localStorage.getItem(TARGET_KEY) || '{}') || {}
  } catch (e) {
    return {}
  }
}

const targets = ref(loadTargets())
const targetVisible = ref(false)
const targetForm = reactive({ code: '', name: '', price: null, target: null, stop: null })
const targetTitle = computed(() => `${targetForm.name}（${targetForm.code}）价格提醒`)

function targetOf(code) {
  return targets.value[code] || null
}

// 现价触发判断：达标 -> 到目标；跌破 -> 破止损
function alertStatus(row) {
  const cfg = targetOf(row.stock.code)
  const price = Number(row.stock.price)
  if (!cfg || !Number.isFinite(price)) return null
  const target = Number(cfg.target)
  const stop = Number(cfg.stop)
  if (target > 0 && price >= target) return { type: 'target', text: '到目标' }
  if (stop > 0 && price <= stop) return { type: 'stop', text: '破止损' }
  return null
}

function rowClassName({ row }) {
  const status = alertStatus(row)
  if (!status) return ''
  return status.type === 'target' ? 'row-hit-target' : 'row-hit-stop'
}

function openTarget(row) {
  const cfg = targetOf(row.stock.code)
  const price = Number(row.stock.price)
  targetForm.code = row.stock.code
  targetForm.name = row.stock.name
  targetForm.price = Number.isFinite(price) ? price : null
  targetForm.target = cfg && Number(cfg.target) > 0 ? Number(cfg.target) : null
  targetForm.stop = cfg && Number(cfg.stop) > 0 ? Number(cfg.stop) : null
  targetVisible.value = true
}

function saveTarget() {
  const target = Number(targetForm.target)
  const stop = Number(targetForm.stop)
  if (!(target > 0) && !(stop > 0)) {
    ElMessage.warning('请至少填写目标价或止损价')
    return
  }
  if (target > 0 && stop > 0 && stop >= target) {
    ElMessage.warning('止损价应低于目标价')
    return
  }
  const cfg = {}
  if (target > 0) cfg.target = target
  if (stop > 0) cfg.stop = stop
  targets.value[targetForm.code] = cfg
  localStorage.setItem(TARGET_KEY, JSON.stringify(targets.value))
  ElMessage.success('价格提醒已保存')
  targetVisible.value = false
}

function clearTarget() {
  delete targets.value[targetForm.code]
  localStorage.setItem(TARGET_KEY, JSON.stringify(targets.value))
  ElMessage.success('价格提醒已清除')
  targetVisible.value = false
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

/* 持仓汇总 */
.pos-summary-card {
  margin-bottom: 16px;
  border: none;
  background: linear-gradient(135deg, #f8fafc 0%, #eef2ff 100%);
}

.pos-summary-card :deep(.el-card__body) {
  padding: 16px 20px;
}

.pos-summary-head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 14px;
}

.pos-summary-title {
  font-size: 15px;
  font-weight: 600;
  color: #1f2937;
}

.pos-summary-sub {
  font-size: 12px;
  color: #94a3b8;
}

.summary-item {
  padding-left: 16px;
  border-left: 1px solid #e2e8f0;
}

.pos-summary-card :deep(.el-col:first-child .summary-item) {
  padding-left: 0;
  border-left: none;
}

.summary-label {
  font-size: 12px;
  color: #64748b;
}

.summary-value {
  margin-top: 6px;
  font-size: 20px;
  font-weight: 700;
  color: #1f2937;
  font-variant-numeric: tabular-nums;
}

.summary-profit {
  font-size: 22px;
}

.summary-rate {
  margin-left: 4px;
  font-size: 13px;
  font-weight: 600;
}

/* 持仓弹窗 */
.pos-price-banner {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding: 12px 16px;
  margin-bottom: 18px;
  border-radius: 8px;
  border: 1px solid #e2e8f0;
  background: linear-gradient(135deg, #eff6ff 0%, #f8fafc 100%);
}

.pos-price-label {
  font-size: 13px;
  color: #64748b;
}

.pos-price-value {
  font-size: 22px;
  font-weight: 700;
  color: #2563eb;
  font-variant-numeric: tabular-nums;
}

.pos-input {
  width: 100%;
}

.pos-dialog :deep(.el-input__inner) {
  height: 38px;
  font-size: 16px;
  font-weight: 600;
  text-align: center;
}

.pos-tip {
  margin-top: 4px;
  padding: 8px 12px;
  border-radius: 6px;
  border: 1px solid #fde68a;
  background: #fffbeb;
  font-size: 12px;
  color: #92400e;
  line-height: 1.6;
}

/* 目标价 / 止损价提醒 */
.target-cell {
  line-height: 1.55;
}

.target-line {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  font-size: 12px;
  color: #606266;
  font-variant-numeric: tabular-nums;
}

.target-label.hit {
  color: #67c23a;
}

.target-label.stop {
  color: #f56c6c;
}

.target-tag {
  margin-top: 4px;
}

.target-empty {
  color: #c0c4cc;
}

:deep(.el-table__row.row-hit-target > td.el-table__cell) {
  background: #f0f9eb !important;
}

:deep(.el-table__row.row-hit-stop > td.el-table__cell) {
  background: #fef0f0 !important;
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
